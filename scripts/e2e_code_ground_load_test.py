#!/usr/bin/env python3
"""
Code ground under load: N students (default 50) use it at the same moment, then every account is checked on its own.

  python3 scripts/e2e_code_ground_load_test.py [http://localhost:8080] [--students 50]

Needs the backend (dev profile, APP_DEV_EXPOSE_TOKENS=true) with the problem bank imported, a reachable Judge0 and the built bank
(scripts/codeground-bank/build). Admin login from ADMIN_EMAIL / ADMIN_PASSWORD or ADMIN_BOOTSTRAP_* of Backend/.env.

Every student, all starting together (a barrier), with Run and Submit spaced by the rate limit as a person would:
  - saves a draft with their own marker, runs the example, submits a correct solution of their own problem (C++ or Python);
  - submits one negative case: wrong answer, time limit (a too-slow solution), runtime error, compile error, or a wrong answer
    followed by the fix;
  - solves the same shared problem in one of the four languages (C++, Python, Java, JavaScript);
  - every second student reads a guide.
Then, per student: the verdicts were right, the submissions list holds exactly their own submissions (their marker in the code),
their draft is theirs, solved / attempted are right, the points on the leaderboard add up, another student's submission is
404, and a second college sees none of it.
"""
import argparse
import concurrent.futures as cf
import json
import os
import re
import statistics
import sys
import threading
import time
import urllib.error
import urllib.request
import uuid

HERE = os.path.dirname(os.path.abspath(__file__))
BANKDIR = os.path.join(HERE, "codeground-bank")
sys.path.insert(0, BANKDIR)
from lib import harness  # noqa: E402

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8080")
ap.add_argument("--students", type=int, default=50)
A = ap.parse_args()
BASE = A.base.rstrip("/")
RUN = uuid.uuid4().hex[:6]
G = "/api/v1/college/student/code-ground"
RATE = float(os.environ.get("CODE_RUN_RATE_LIMIT_SECONDS", "5")) + 0.3
POINTS = {"EASY": 10, "MEDIUM": 20, "HARD": 40}
GUIDE_POINTS = 5
LANGS = ["cpp", "python", "java", "javascript"]
COMMENT = {"cpp": "//", "java": "//", "javascript": "//", "python": "#"}

lock = threading.Lock()
passed = failed = 0
failures = []
stats = {"submit_ms": [], "run_ms": [], "judge_busy": 0, "server_errors": 0, "rate_limited": 0}


def env_file():
    out = {}
    try:
        for line in open(os.path.join(HERE, "..", "Backend", ".env"), encoding="utf-8"):
            m = re.match(r"^([A-Z_]+)=(.*)$", line.strip())
            if m:
                out[m.group(1)] = m.group(2).strip().strip("'\"")
    except OSError:
        pass
    return out


ENV = env_file()
ADMIN = (os.environ.get("ADMIN_EMAIL") or ENV.get("ADMIN_BOOTSTRAP_EMAIL") or "admin@proveyu.local",
         os.environ.get("ADMIN_PASSWORD") or ENV.get("ADMIN_BOOTSTRAP_PASSWORD") or "Admin@1234")


def _call(method, path, body=None, token=None, timeout=300):
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=None if body is None else json.dumps(body).encode(), method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            c = r.read()
            return r.status, json.loads(c) if c else {}
    except urllib.error.HTTPError as e:
        c = e.read()
        try:
            return e.code, json.loads(c)
        except Exception:
            return e.code, {"raw": c[:300].decode("utf-8", "replace")}


def call(method, path, body=None, token=None, timeout=300):
    for _ in range(8):
        s, r = _call(method, path, body, token, timeout)
        if s == 429 and isinstance(r, dict) and r.get("errorCode") == "RATE_LIMIT_EXCEEDED":
            time.sleep(61)  # the per-address limit on sign-in (brute-force protection)
            continue
        if s >= 500 and s != 503:
            with lock:
                stats["server_errors"] += 1
        return s, r
    return s, r


def check(name, cond, detail=""):
    global passed, failed
    with lock:
        if cond:
            passed += 1
        else:
            failed += 1
            failures.append("%s  %s" % (name, str(detail)[:300]))
            print("  FAIL  %s  %s" % (name, str(detail)[:300]), flush=True)
    return cond


def college(tag, n, adm):
    domain = "%s%s.edu.in" % (tag, RUN)
    email = "tpo@" + domain
    s, r = call("POST", "/api/v1/college/auth/register", {
        "collegeName": "Load Test College %s %s" % (tag.upper(), RUN), "aicteCode": "AICTE-%s-%s" % (tag, RUN), "university": "Mumbai University",
        "city": "Pune", "state": "Maharashtra", "emailDomain": domain, "tpoName": "TPO " + tag,
        "tpoPhone": "9" + str(int(time.time() * 1000))[-9:], "tpoEmail": email, "password": "Secret123", "acceptTerms": True})
    check("register college " + tag, s == 201, r)
    call("POST", "/api/v1/auth/verify-email", {"token": r["data"]["devVerificationToken"]})
    s, r = call("POST", "/api/v1/auth/login", {"email": email, "password": "Secret123"})
    tpo = r["data"]["token"]
    if r["data"].get("collegeApprovalStatus") == "PENDING":
        s, r = call("GET", "/api/v1/admin/colleges?status=PENDING", token=adm)
        c = next(x for x in r["data"] if x.get("tpoEmail") == email)
        call("POST", "/api/v1/admin/colleges/%s/decision" % c["collegeId"], {"status": "APPROVED", "note": "load test"}, adm)
    s, r = call("POST", "/api/v1/college/settings/branches", {"code": "CSE", "name": "Computer Science"}, tpo)
    branch = r["data"]["id"]
    out = []
    for i in range(n):
        se = "s%02d.%s@%s" % (i, RUN, domain)
        s, r = call("POST", "/api/v1/college/students", {
            "rollNumber": "%s%s%02d" % (tag.upper(), RUN, i), "firstName": "Load%s" % tag.upper(), "lastName": "Student%02d" % i, "email": se,
            "phone": "91000%05d" % i, "branchId": branch, "batchYear": time.localtime().tm_year + 1, "cgpa": 8.0, "tenthPercent": 85,
            "twelfthPercent": 85, "activeBacklogs": 0, "gapYears": 0, "skills": ["C++"]}, tpo)
        check("create student %s%d" % (tag, i), s == 201, r)
        s, r = call("POST", "/api/v1/auth/forgot-password", {"email": se})
        call("POST", "/api/v1/auth/reset-password", {"email": se, "resetToken": (r.get("data") or {}).get("devOtp"), "newPassword": "Student123"})
        s, r = call("POST", "/api/v1/auth/login", {"email": se, "password": "Student123"})
        check("student %s%d signs in" % (tag, i), s == 200, r)
        out.append(Student(i, r["data"]["token"], se, "Load%s Student%02d" % (tag.upper(), i)))
    return tpo, out


class Student:
    def __init__(self, i, token, email, name):
        self.i, self.token, self.email, self.name = i, token, email, name
        self.last = {"run": 0.0, "submit": 0.0}
        self.expect = []          # (problem, verdict) of every submission
        self.solved, self.tried = set(), set()
        self.points = 0
        self.draft = None

    def act(self, kind, key, body):
        for attempt in range(60):
            wait = self.last[kind] + RATE - time.time()
            if wait > 0:
                time.sleep(wait)
            self.last[kind] = time.time()
            t = time.time()
            s, r = call("POST", "%s/problems/%s/%s" % (G, key, kind), body, self.token)
            if s == 429:
                with lock:
                    stats["rate_limited"] += 1
                continue
            if s == 503:  # judge busy: the student clicks again a little later
                with lock:
                    stats["judge_busy"] += 1
                time.sleep(3 + attempt)
                continue
            with lock:
                stats[kind + "_ms"].append((time.time() - t) * 1000)
            return s, r.get("data") or {}
        return s, {}


def marked(st, lang, code):
    return "%s owner %s\n%s" % (COMMENT[lang], st.email, code)


def main():
    bank = {}
    for tdir in sorted(os.listdir(os.path.join(BANKDIR, "build"))):
        for f in sorted(os.listdir(os.path.join(BANKDIR, "build", tdir))):
            b = json.load(open(os.path.join(BANKDIR, "build", tdir, f), encoding="utf-8"))
            b["_dir"] = os.path.join(BANKDIR, "bank", tdir, b["key"])
            bank[b["key"]] = b

    def prog(key, lang, file=None, solution=None):
        b = bank[key]
        src = solution if solution is not None else open(os.path.join(b["_dir"], file), encoding="utf-8").read()
        return harness.program(lang, b["args"], b["returnType"], b.get("cycle", False), b.get("answerOrder"), src)

    s, r = call("POST", "/api/v1/auth/login", {"email": ADMIN[0], "password": ADMIN[1]})
    adm = r["data"]["token"]
    s, r = call("GET", "/api/v1/college/student/code-ground", token=None)
    print("== Setup (run %s): %d students in college A, 2 in college B" % (RUN, A.students), flush=True)
    tpoA, students = college("la", A.students, adm)
    tpoB, others = college("lb", 2, adm)

    s, ov = call("GET", G, token=students[0].token)
    daily = ov["data"]["daily"]["key"]
    shared = "largest-of-three"
    reserved = {daily, shared, "two-sum", "sum-of-digits", "reverse-string"}
    tle = [k for k, b in bank.items() if os.path.exists(os.path.join(b["_dir"], "naive.cpp")) and k not in reserved]
    own = [k for k, b in sorted(bank.items(), key=lambda kv: (kv[1]["topicKey"], kv[0]))
           if b["difficulty"] in ("EASY", "MEDIUM") and k not in reserved and k not in tle]
    own = own[:: max(1, len(own) // A.students)][: A.students]
    shared_solution = {
        "cpp": "int solve(int a, int b, int c) { return max(a, max(b, c)); }",
        "python": "def solve(a, b, c):\n    return max(a, b, c)\n",
        "java": "static int solve(int a, int b, int c) { return Math.max(a, Math.max(b, c)); }",
        "javascript": "function solve(a, b, c) { return Math.max(a, b, c); }",
    }

    barrier = threading.Barrier(len(students))

    def scenario(st):
        i = st.i
        mine, lang = own[i % len(own)], ("cpp", "python")[i % 2]
        barrier.wait()  # everybody starts at the same moment
        # draft, run, correct submission of their own problem
        st.draft = marked(st, lang, bank[mine]["starters"][lang])
        s, _ = call("PUT", "%s/problems/%s/draft" % (G, mine), {"language": lang, "code": st.draft}, st.token)
        check("s%02d saves a draft" % i, s == 200, s)
        s, d = st.act("run", mine, {"language": lang, "code": marked(st, lang, prog(mine, lang, "solution." + ("cpp" if lang == "cpp" else "py")))})
        check("s%02d run on the example passes" % i, s == 200 and d.get("passed") is True, (s, d.get("error"), d.get("compileError")))
        s, d = st.act("submit", mine, {"language": lang, "code": marked(st, lang, prog(mine, lang, "solution." + ("cpp" if lang == "cpp" else "py")))})
        check("s%02d correct %s on %s ACCEPTED" % (i, lang, mine), d.get("verdict") == "ACCEPTED", (s, d.get("verdict"), d.get("passedCount"), d.get("totalCount")))
        st.expect.append((mine, "ACCEPTED"))
        st.solved.add(mine)
        st.points += POINTS[bank[mine]["difficulty"]]
        # one negative case
        case = i % 5
        if case == 0:
            key, l, code, want = "two-sum", "python", prog("two-sum", "python", solution="def solve(nums, target):\n    return [0, 0]\n"), "WRONG_ANSWER"
        elif case == 1:
            key = tle[i % len(tle)]
            l, code, want = "cpp", prog(key, "cpp", "naive.cpp"), "TIME_LIMIT"
        elif case == 2:
            key, l, code, want = "sum-of-digits", "python", prog("sum-of-digits", "python", solution="def solve(n):\n    raise ValueError('boom')\n"), "RUNTIME_ERROR"
        elif case == 3:
            key, l, code, want = "reverse-string", "cpp", "int main( { this is not C++", "COMPILE_ERROR"
        else:
            key, l, code, want = "two-sum", "cpp", prog("two-sum", "cpp", solution="vector<int> solve(vector<int>& nums, int target) { return {0, 0}; }"), "WRONG_ANSWER"
        s, d = st.act("submit", key, {"language": l, "code": marked(st, l, code)})
        check("s%02d negative %s on %s gives %s" % (i, l, key, want), d.get("verdict") == want, (s, d.get("verdict"), d.get("passedCount"), d.get("totalCount")))
        if want == "COMPILE_ERROR":
            check("s%02d sees the compiler message" % i, bool(d.get("compileError")), d.get("compileError"))
        st.expect.append((key, want))
        if case == 4:  # fixes it
            s, d = st.act("submit", key, {"language": "cpp", "code": marked(st, "cpp", prog("two-sum", "cpp", "solution.cpp"))})
            check("s%02d fixed two-sum ACCEPTED" % i, d.get("verdict") == "ACCEPTED", (s, d.get("verdict")))
            st.expect.append((key, "ACCEPTED"))
            st.solved.add(key)
            st.points += POINTS[bank[key]["difficulty"]]
        else:
            st.tried.add(key)
        # the shared problem in one of the four languages, by everyone at about the same time
        l = LANGS[i % 4]
        s, d = st.act("submit", shared, {"language": l, "code": marked(st, l, prog(shared, l, solution=shared_solution[l]))})
        check("s%02d %s on the shared problem ACCEPTED" % (i, l), d.get("verdict") == "ACCEPTED", (s, d.get("verdict"), d.get("compileError")))
        st.expect.append((shared, "ACCEPTED"))
        st.solved.add(shared)
        st.points += POINTS[bank[shared]["difficulty"]]
        if i % 2 == 0:
            s, _ = call("POST", "%s/topics/basics/guide/complete" % G, token=st.token)
            check("s%02d marks the basics guide read" % i, s == 200, s)
            st.points += GUIDE_POINTS

    print("== %d students use Code ground at the same time" % len(students), flush=True)
    t0 = time.time()
    with cf.ThreadPoolExecutor(len(students)) as ex:
        for f in [ex.submit(scenario, st) for st in students]:
            try:
                f.result()
            except Exception as e:  # a crash in one student's thread is a failure, not the end of the test
                check("student thread finished", False, repr(e))
    took = time.time() - t0
    sm = sorted(stats["submit_ms"])
    print("  done in %.0f s: %d submits (median %.1f s, 95%% %.1f s, max %.1f s), %d runs, judge busy %d, rate limited %d, server errors %d" % (
        took, len(sm), statistics.median(sm) / 1000, sm[int(len(sm) * 0.95) - 1] / 1000, sm[-1] / 1000, len(stats["run_ms"]),
        stats["judge_busy"], stats["rate_limited"], stats["server_errors"]), flush=True)

    print("== Every account holds only its own data", flush=True)
    time.sleep(1)
    first_ids = {}
    for st in students:
        s, r = call("GET", "%s/submissions?days=1" % G, token=st.token)
        items = r["data"]["items"]
        check("s%02d has exactly its %d submissions" % (st.i, len(st.expect)), len(items) == len(st.expect), (len(items), len(st.expect)))
        got = sorted((x["problemKey"], x["verdict"]) for x in items)
        check("s%02d submissions are its own problems and verdicts" % st.i, got == sorted(st.expect), (got, sorted(st.expect)))
        if items:
            first_ids[st.i] = items[0]["id"]
            for x in items:
                s, c = call("GET", "%s/submissions/%s" % (G, x["id"]), token=st.token)
                check("s%02d submission %s holds its own code" % (st.i, x["id"]), s == 200 and ("owner " + st.email) in c["data"]["code"], s)
        mine = own[st.i % len(own)]
        lang = ("cpp", "python")[st.i % 2]
        s, p = call("GET", "%s/problems/%s" % (G, mine), token=st.token)
        check("s%02d draft is its own" % st.i, (p["data"]["drafts"] or {}).get(lang) == st.draft, (p["data"]["drafts"] or {}).get(lang, "")[:60])
        s, ov = call("GET", G, token=st.token)
        cards = {c["key"]: c for t in ov["data"]["topics"] for c in t["problems"]}
        solved = {k for k, c in cards.items() if c["solved"]}
        tried = {k for k, c in cards.items() if c["attempted"] and not c["solved"]}
        check("s%02d solved problems are exactly its own" % st.i, solved == st.solved, (sorted(solved), sorted(st.solved)))
        check("s%02d tried-but-unsolved problems are exactly its own" % st.i, tried == st.tried, (sorted(tried), sorted(st.tried)))
        s, lb = call("GET", "%s/leaderboard?period=all&scope=college" % G, token=st.token)
        me = lb["data"]["me"]
        check("s%02d leaderboard points %d" % (st.i, st.points), me["points"] == st.points and me["solved"] == len(st.solved),
              (me["points"], st.points, me["solved"], len(st.solved)))
        check("s%02d leaderboard counts the %d students of its college" % (st.i, len(students)), lb["data"]["participants"] == len(students),
              lb["data"]["participants"])
    by_name = {st.name: st for st in students}
    s, lb = call("GET", "%s/leaderboard?period=all&scope=college" % G, token=students[0].token)
    for row in lb["data"]["top"]:
        st = by_name.get(row["name"])
        check("leaderboard row %s belongs to this college" % row["name"], st is not None, row)
        if st:
            check("leaderboard row %s shows its own points" % row["name"], row["points"] == st.points, (row["points"], st.points))
    s, lb = call("GET", "/api/v1/college/code-ground/leaderboard?period=all", token=tpoA)
    check("college A staff see their leaderboard", s == 200, s)
    if s == 200:
        rows = lb["data"].get("top") or lb["data"].get("rows") or []
        check("college A staff leaderboard lists only college A", all(r["name"] in by_name for r in rows) and len(rows) > 0, [r["name"] for r in rows][:5])
    # someone else's submission
    for st in students:
        other = first_ids.get((st.i + 1) % len(students))
        if other:
            s, _ = call("GET", "%s/submissions/%s" % (G, other), token=st.token)
            check("s%02d cannot read s%02d's submission" % (st.i, (st.i + 1) % len(students)), s == 404, s)
    # another college sees none of it
    b0 = others[0]
    s, lb = call("GET", "%s/leaderboard?period=all&scope=college" % G, token=b0.token)
    check("college B leaderboard has none of college A", s == 200 and not any(r["name"] in by_name for r in lb["data"]["top"]), [r["name"] for r in lb["data"]["top"]][:5])
    s, r = call("GET", "%s/submissions?days=1" % G, token=b0.token)
    check("college B student has no submissions", s == 200 and r["data"]["items"] == [], len(r["data"]["items"]))
    s, ov = call("GET", G, token=b0.token)
    check("college B student has nothing solved", not any(c["solved"] or c["attempted"] for t in ov["data"]["topics"] for c in t["problems"]))
    s, _ = call("GET", "%s/submissions/%s" % (G, first_ids.get(0)), token=b0.token)
    check("college B student cannot read college A's submission", s == 404, s)
    s, _ = call("GET", "/api/v1/college/code-ground/leaderboard?period=all", token=tpoB)
    s2, lb = call("GET", "/api/v1/college/code-ground/leaderboard?period=all", token=tpoB)
    rows = (lb.get("data") or {}).get("top") or []
    check("college B staff leaderboard has none of college A", s2 == 200 and not any(r["name"] in by_name for r in rows), [r["name"] for r in rows][:5])
    s, h = call("GET", "/actuator/health")
    check("backend healthy after the load", s == 200 and "UP" in json.dumps(h), h)

    print("\n== %d passed, %d failed (run %s)" % (passed, failed, RUN))
    for f in failures[:60]:
        print("  - " + f)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
