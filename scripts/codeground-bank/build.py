#!/usr/bin/env python3
"""
Builds and checks the Code ground problem bank.

    python3 scripts/codeground-bank/build.py                     every problem
    python3 scripts/codeground-bank/build.py arrays two-sum      only these topics / problems
    python3 scripts/codeground-bank/build.py --force --jobs 4    rebuild also unchanged problems, 4 at a time

Per problem (bank/<NN-topic>/<problem>/):
    problem.json    statement, signature, visible tests (with expected output), given hidden tests, timeLimitMs, ...
    gen.py          generate(rng, h) -> more hidden test inputs (see lib/gen.py)
    solution.py     reference solve() in Python 3.8   (required)
    solution.cpp    reference solve() in C++ (gnu++14) (required)
    solution.java / solution.js   optional, checked the same way
    brute.py        optional: an obviously-correct slow solve(), compared on every non-stress test
    naive.cpp       optional: a too-slow solve() that must hit the time limit on a stress test

Checks: every input fits the parameters; at least 50 tests; all reference solutions give the same answer on every test and match
every expected output already given; each run of tests uses at most half of the time limit in every language; the empty starter
in all four languages compiles and reads every test. Output: build/<NN-topic>/<problem>.json (used by export_sql.py).
"""
import argparse
import ast
import concurrent.futures as cf
import hashlib
import importlib.util
import json
import os
import re
import sys
import time
import traceback
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from lib import harness, judge, gen as genlib  # noqa: E402

BANK = os.path.join(HERE, "bank")
OUT = os.path.join(HERE, "build")
MIN_TESTS = 50
MAX_TESTS = 120
MAX_VISIBLE = 10
MAX_USAGE = 0.5            # a reference solution may use at most this share of the limit in any run
MAX_PROBLEM_BYTES = 2_500_000  # all tests of one problem (inputs + outputs)
MAX_INPUT_BYTES = 600_000     # one test input (the judge takes at most 1 MB of stdin per run)
LEVELS = ("EASY", "MEDIUM", "HARD")
KEY = re.compile(r"^[a-z0-9][a-z0-9-]{1,58}[a-z0-9]$")
NAME = re.compile(r"^[a-z][a-zA-Z0-9]{0,20}$")
REF_LANGS = {"python": "solution.py", "cpp": "solution.cpp", "java": "solution.java", "javascript": "solution.js"}
PY39 = re.compile(r"\b(math\.lcm|functools\.cache\b|from functools import cache\b|removeprefix|removesuffix|bit_count|"
                  r"itertools\.pairwise|from itertools import pairwise|zoneinfo|graphlib|math\.nextafter|math\.ulp|"
                  r"strict\s*=\s*True)\b|(?<![\w.])(list|dict|set|tuple)\[")
JS_NEW = re.compile(r"\?\?|\?\.(?!\d)|\.at\(|\.replaceAll\(|\.findLast|\.toSorted\(|\.flat\(|Object\.hasOwn|structuredClone|#\w+\s*[=;(]")


def topics():
    out = []
    for d in sorted(os.listdir(BANK)):
        p = os.path.join(BANK, d, "topic.json")
        if os.path.isfile(p):
            out.append((d, json.load(open(p, encoding="utf-8"))))
    return out


def problem_dirs(topic_dir):
    base = os.path.join(BANK, topic_dir)
    items = []
    for d in os.listdir(base):
        pj = os.path.join(base, d, "problem.json")
        if os.path.isfile(pj):
            items.append((json.load(open(pj, encoding="utf-8")).get("order", 999), d))
    return [os.path.join(base, d) for _, d in sorted(items)]


def source_hash(pdir):
    h = hashlib.sha256()
    for root in (pdir, os.path.join(HERE, "lib")):
        for name in sorted(os.listdir(root)):
            p = os.path.join(root, name)
            if os.path.isfile(p) and not name.endswith(".pyc"):
                h.update(name.encode())
                h.update(open(p, "rb").read())
    h.update(open(os.path.abspath(__file__), "rb").read())
    return h.hexdigest()


# ------------------------------------------------------------------------------------------------------------- input checks

def input_problem(args, cycle, text):
    """None when text is exactly one case for these parameters."""
    lines = text.split("\n")
    at = 0

    def take():
        nonlocal at
        if at >= len(lines):
            return None
        at += 1
        return lines[at - 1]

    def is_int(t):
        return re.fullmatch(r"-?\d{1,10}", t) is not None and genlib.INT_MIN <= int(t) <= genlib.INT_MAX

    for a in args:
        t, n = a["type"], a["name"]
        line = take()
        if line is None:
            return "'%s' is missing" % n
        if line != line.rstrip() and t != "string":
            return "'%s' has trailing spaces" % n
        if t == "int" and not is_int(line.strip()):
            return "'%s' needs one 32-bit integer, got %r" % (n, line[:40])
        if t in ("int[]", "ListNode") and not all(is_int(x) for x in line.split()):
            return "'%s' needs 32-bit integers separated by spaces" % n
        if t == "TreeNode" and not all(x == "null" or is_int(x) for x in line.split()):
            return "'%s' needs integers or null" % n
        if t == "TreeNode" and line.split()[:1] == ["null"]:
            return "'%s': an empty tree is an empty line, not 'null'" % n
        if t == "ListNode" and cycle:
            pos = take()
            if pos is None or not is_int(pos.strip()) or not -1 <= int(pos) < max(1, len(line.split())):
                return "'%s' needs the pos line (-1 or an index of the list)" % n
        if t == "int[][]":
            if not is_int(line.strip()) or int(line) < 0:
                return "'%s' starts with the number of rows" % n
            for _ in range(int(line)):
                row = take()
                if row is None or not all(is_int(x) for x in row.split()):
                    return "'%s' has fewer rows than it says, or a bad row" % n
    if at != len(lines):
        return "there are %d more lines than the parameters read" % (len(lines) - at)
    return None


def py38_problems(src):
    errors = []
    try:
        ast.parse(src, feature_version=(3, 8))
    except SyntaxError as e:
        errors.append("solution.py is not Python 3.8 syntax: line %s: %s" % (e.lineno, e.msg))
    for m in PY39.finditer(src):
        errors.append("solution.py uses %r (newer than Python 3.8, the judge's version)" % m.group(0))
    return errors


# --------------------------------------------------------------------------------------------------------------------- build

def roadmap(topic_dir):
    """bank/<topic>/roadmap.json: {"problems": {key: {"order": n, "pattern": "..."}}} written with the guide; wins over problem.json."""
    p = os.path.join(BANK, topic_dir, "roadmap.json")
    return json.load(open(p, encoding="utf-8")).get("problems", {}) if os.path.isfile(p) else {}


def build_problem(topic_dir, topic, pdir, force=False, quick=False):
    key = os.path.basename(pdir)
    out_path = os.path.join(OUT, topic_dir, key + ".json")
    digest = source_hash(pdir)
    if not force and os.path.isfile(out_path):
        try:
            if json.load(open(out_path, encoding="utf-8")).get("sourceHash") in (digest, "quick:" + digest if quick else None):
                return key, "unchanged", []
        except Exception:
            pass
    p = json.load(open(os.path.join(pdir, "problem.json"), encoding="utf-8"))
    errors, notes = [], []
    if p.get("key") != key or not KEY.match(key):
        errors.append("problem.json key must equal the folder name and be 3-60 small letters, digits, hyphens")
    for f in ("title", "statement", "hint"):
        if not isinstance(p.get(f), str) or len(p[f].strip()) < 3:
            errors.append("problem.json needs %s" % f)
    if p.get("difficulty") not in LEVELS:
        errors.append("difficulty is EASY, MEDIUM or HARD")
    args, ret = p.get("args") or [], p.get("returnType")
    cycle, order = bool(p.get("cycle")), p.get("answerOrder")
    errors += harness.check_signature(args, ret, order)
    names = [a.get("name") for a in args]
    if any(not NAME.match(n or "") for n in names) or len(set(names)) != len(names):
        errors.append("parameter names: distinct, letters and digits, starting with a small letter")
    base_ms = p.get("timeLimitMs", 1000)
    if not isinstance(base_ms, int) or not 200 <= base_ms <= 2000:
        errors.append("timeLimitMs (C++ limit for one run of tests) is 200 to 2000")
    if errors:
        return key, "error", errors

    visible = [dict(input=t["input"], output=harness.normalize(t["output"])) for t in p.get("tests", [])]
    given = [dict(input=t["input"], output=harness.normalize(t["output"])) for t in p.get("hiddenTests", [])]
    generated = []
    gpath = os.path.join(pdir, "gen.py")
    if os.path.isfile(gpath):
        spec = importlib.util.spec_from_file_location("gen_" + key.replace("-", "_"), gpath)
        mod = importlib.util.module_from_spec(spec)
        try:
            spec.loader.exec_module(mod)
            items = mod.generate(genlib.new_rng(zlib.crc32(key.encode())), genlib)
        except Exception:
            return key, "error", ["gen.py failed:\n" + traceback.format_exc(limit=4)]
        for it in items:
            generated.append(dict(input=str(it), output=None, stress=isinstance(it, genlib.Stress)))
    else:
        errors.append("gen.py is missing")

    if not 2 <= len(visible) <= MAX_VISIBLE:
        errors.append("give 2 to %d visible tests" % MAX_VISIBLE)
    seen = {}
    tests = []
    for kind, lst in (("visible", visible), ("given", given), ("generated", generated)):
        for t in lst:
            k = t["input"]
            if k in seen:
                if kind == "visible":
                    errors.append("two visible tests have the same input")
                if t.get("stress"):
                    tests[seen[k]]["stress"] = True  # the kept copy is the stress test now
                continue  # a repeated hidden test is dropped
            seen[k] = len(tests)
            why = input_problem(args, cycle, t["input"])
            if len(t["input"]) > MAX_INPUT_BYTES:
                why = "the input is %d bytes; at most %d (use smaller sizes or values, and lower the constraints)" % (
                    len(t["input"]), MAX_INPUT_BYTES)
            if why:
                errors.append("%s test %r...: %s" % (kind, t["input"][:60], why))
            tests.append(dict(t, kind=kind, stress=t.get("stress", False)))
    exhaustive = bool(p.get("exhaustiveTests"))  # every possible input is a test (e.g. a single small n): fewer than 50 is fine
    if len(tests) < (5 if exhaustive else MIN_TESTS):
        errors.append("only %d distinct tests; at least %d are needed (add more to gen.py)%s" % (
            len(tests), 5 if exhaustive else MIN_TESTS, "" if exhaustive else
            '; if gen.py already covers every input the constraints allow, set "exhaustiveTests": true in problem.json'))
    if len(tests) > MAX_TESTS:
        errors.append("%d tests; at most %d" % (len(tests), MAX_TESTS))
    if not any(t["stress"] for t in tests):
        errors.append("gen.py marks no test with h.stress() (the largest sizes the constraints allow)")
    if errors:
        return key, "error", errors

    # ---------------------------------------------------------------- reference solutions
    refs = {}
    for lang, fname in REF_LANGS.items():
        path = os.path.join(pdir, fname)
        if os.path.isfile(path):
            refs[lang] = open(path, encoding="utf-8").read()
    for need in ("python", "cpp"):
        if need not in refs:
            errors.append("%s is missing" % REF_LANGS[need])
    if "python" in refs:
        errors += py38_problems(refs["python"])
    if "javascript" in refs:
        errors += ["solution.js uses %r (newer than Node.js 12, the judge's version)" % m.group(0) for m in JS_NEW.finditer(refs["javascript"])]
    if errors:
        return key, "error", errors

    answers = {}
    usage = {}
    for lang, code in refs.items():
        prog = judge.Program(lang, harness.program(lang, args, ret, cycle, order, code))
        try:
            if prog.error:
                return key, "error", ["%s does not compile:\n%s" % (REF_LANGS[lang], prog.error[:3000])]
            res, use = judge.judge(prog, tests, base_ms)
        finally:
            prog.close()
        bad = [(i, r) for i, r in enumerate(res) if r["status"] != "OK"]
        if bad:
            i, r = bad[0]
            return key, "error", ["%s: %s on test %d (%s%s) %s\n%s" % (REF_LANGS[lang], r["status"], i + 1, tests[i]["kind"],
                                  ", stress" if tests[i]["stress"] else "", tests[i]["input"][:80].replace("\n", " | "),
                                  (r["error"] or "")[-1200:]) + "  [%d of %d tests failed]" % (len(bad), len(tests))]
        answers[lang] = [harness.normalize(r["answer"]) for r in res]
        usage[lang] = max(u for _, u in use)
        slow = [(g, u) for g, u in use if u > MAX_USAGE]
        if slow:
            g, u = max(slow, key=lambda x: x[1])
            errors.append("%s uses %.0f%% of the %s time limit (%d ms) on tests %s: make it faster, the tests smaller, or raise "
                          "timeLimitMs" % (REF_LANGS[lang], u * 100, lang, judge.limit_ms(base_ms, lang), [i + 1 for i in g][:8]))
    ref = answers["cpp"]
    for lang, ans in answers.items():
        for i, (a, b) in enumerate(zip(ans, ref)):
            if a != b:
                errors.append("%s and solution.cpp disagree on test %d %r: %r vs %r" % (REF_LANGS[lang], i + 1,
                              tests[i]["input"][:80], a[:120], b[:120]))
                break
    for i, t in enumerate(tests):
        if t["output"] is not None and t["output"] != ref[i]:
            errors.append("the expected output of %s test %r is %r but the reference solutions give %r" % (
                t["kind"], t["input"][:80], t["output"][:120], ref[i][:120]))
    if any(not a for a in ref) and ret not in ("string", "int[]", "string[]", "int[][]", "string[][]", "ListNode", "TreeNode"):
        errors.append("an answer is empty")
    if errors:
        return key, "error", errors[:12]
    for i, t in enumerate(tests):
        t["output"] = ref[i]

    # ---------------------------------------------------------------- brute force and naive
    if os.path.isfile(os.path.join(pdir, "brute.py")):
        small = [i for i, t in enumerate(tests) if not t["stress"]]
        prog = judge.Program("python", harness.program("python", args, ret, cycle, order, open(os.path.join(pdir, "brute.py")).read()))
        try:
            res, _ = judge.judge(prog, [tests[i] for i in small], 2000)  # python limit: 10 s per run
        finally:
            prog.close()
        for k, i in enumerate(small):
            r = res[k]
            if r["status"] != "OK":
                errors.append("brute.py: %s on test %d %r (keep brute-force tests small or mark them stress)" % (
                    r["status"], i + 1, tests[i]["input"][:80]))
                break
            if harness.normalize(r["answer"]) != ref[i]:
                errors.append("brute.py disagrees with the reference on test %d %r: %r vs %r" % (
                    i + 1, tests[i]["input"][:80], harness.normalize(r["answer"])[:120], ref[i][:120]))
                break
    if os.path.isfile(os.path.join(pdir, "naive.cpp")):
        heavy = [i for i, t in enumerate(tests) if t["stress"]]
        prog = judge.Program("cpp", harness.program("cpp", args, ret, cycle, order, open(os.path.join(pdir, "naive.cpp")).read()))
        try:
            if prog.error:
                errors.append("naive.cpp does not compile:\n" + prog.error[:2000])
            else:
                res, _ = judge.judge(prog, [dict(tests[i], output=None) for i in heavy], base_ms)
                if not any(r["status"] == "TLE" for r in res):
                    errors.append("naive.cpp finishes every stress test in time: make the stress tests bigger or lower timeLimitMs")
        finally:
            prog.close()

    # ---------------------------------------------------------------- empty starters in all four languages
    starters = harness.starters(args, ret, cycle, order)
    for lang, code in starters.items():
        if quick and lang not in ("python", "cpp"):
            continue
        prog = judge.Program(lang, code)
        try:
            if prog.error:
                errors.append("the %s starter does not compile:\n%s" % (lang, prog.error[:2000]))
                continue
            res, use = judge.judge(prog, tests, base_ms)
        finally:
            prog.close()
        bad = [i for i, r in enumerate(res) if r["status"] != "OK"]
        if bad:
            errors.append("the empty %s starter fails (%s) on test %d %r: %s" % (lang, res[bad[0]]["status"], bad[0] + 1,
                          tests[bad[0]]["input"][:80], (res[bad[0]]["error"] or "")[-800:]))
        elif max(u for _, u in use) > MAX_USAGE:
            errors.append("reading the input alone uses %.0f%% of the %s time limit: make the largest tests smaller" % (
                max(u for _, u in use) * 100, lang))
        usage.setdefault("starter-" + lang, max(u for _, u in use) if not bad else None)
    size = sum(len(t["input"]) + len(t["output"]) for t in tests)
    if size > MAX_PROBLEM_BYTES:
        errors.append("the tests take %.1f MB; keep one problem under %.1f MB" % (size / 1e6, MAX_PROBLEM_BYTES / 1e6))
    if errors:
        return key, "error", errors[:12]

    vis = [dict(input=t["input"], output=t["output"]) for t in tests if t["kind"] == "visible"]
    hid = [dict(input=t["input"], output=t["output"]) for t in tests if t["kind"] != "visible"]
    data = dict(
        key=key, topicKey=topic["key"], title=p["title"].strip(), difficulty=p["difficulty"], statement=p["statement"].strip(),
        inputFormat=p.get("inputFormat") or [], hint=p["hint"].strip(), note=p.get("note") or None, pattern=p.get("pattern"),
        args=args, returnType=ret, cycle=cycle, answerOrder=order, timeLimitMs=base_ms, harness=2,
        tests=vis, hiddenTests=hid, starters=starters, solution=dict(language="cpp", code=refs["cpp"].strip("\n") + "\n"),
        order=p.get("order", 999), stats=dict(tests=len(tests), bytes=size, usage={k: round(v, 3) for k, v in usage.items() if v is not None}),
        sourceHash=digest if not quick else "quick:" + digest)
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))
    return key, "ok", notes + ["%d tests (%d visible), %.0f KB, max time use %s" % (
        len(tests), len(vis), size / 1024, ", ".join("%s %.0f%%" % (k, v * 100) for k, v in sorted(usage.items()) if v is not None))]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("only", nargs="*", help="topic keys, topic folders or problem keys")
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--jobs", type=int, default=2)
    ap.add_argument("--quick", action="store_true", help="skip the Java / JavaScript starter runs (while writing a problem)")
    a = ap.parse_args()
    work = []
    for tdir, t in topics():
        for pdir in problem_dirs(tdir):
            k = os.path.basename(pdir)
            if not a.only or tdir in a.only or t["key"] in a.only or k in a.only:
                work.append((tdir, t, pdir))
    if not work:
        print("nothing matches", a.only)
        return 1
    started = time.time()
    failed = 0
    with cf.ThreadPoolExecutor(max_workers=a.jobs) as ex:
        futs = {ex.submit(build_problem, tdir, t, pdir, a.force, a.quick): (tdir, pdir) for tdir, t, pdir in work}
        for fut in cf.as_completed(futs):
            tdir, pdir = futs[fut]
            try:
                key, status, msgs = fut.result()
            except Exception:
                key, status, msgs = os.path.basename(pdir), "error", [traceback.format_exc()]
            if status == "error":
                failed += 1
                print("FAIL %s/%s" % (tdir, key))
                for m in msgs:
                    print("   - " + m.replace("\n", "\n     "))
            elif status == "ok":
                print("ok   %s/%s  %s" % (tdir, key, "; ".join(msgs)))
            else:
                print("same %s/%s  (unchanged since its last good build; --force to run it again)" % (tdir, key))
            sys.stdout.flush()
    print("\n%d problems, %d failed, %.0f s" % (len(work), failed, time.time() - started))
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
