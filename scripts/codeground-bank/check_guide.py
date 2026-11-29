#!/usr/bin/env python3
"""
Checks bank/<topic>/guide.json and roadmap.json:
  - slide fields, levels in order (Beginner, then Intermediate, then Advanced), 8..40 slides
  - every code snippet compiles: Python (3.8 syntax), JavaScript (node --check), Java (inside a class Main), C++ (gnu++14);
    a snippet is top-level declarations: functions / classes (with helper code), not loose statements
  - SVG visuals are safe and self-contained
  - practice problem keys exist in this topic; roadmap.json lists every problem of the topic once
    python3 scripts/codeground-bank/check_guide.py [topic ...]
"""
import ast
import json
import os
import re
import subprocess
import sys
import tempfile

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from lib import judge  # noqa: E402  (for the machine-wide slot lock)
from build import JS_NEW, PY39  # noqa: E402

BANK = os.path.join(HERE, "bank")
LEVELS = ["Beginner", "Intermediate", "Advanced"]
TAGS = {"Why it matters", "Real-world use", "Core idea", "Syntax", "Pattern", "Template", "Complexity", "Pitfalls",
        "Interview tips", "Practice", "Roadmap"}
LANGS = ("python", "javascript", "java", "cpp")
SVG_BAD = re.compile(r"<\s*script|<\s*foreignObject|\son\w+\s*=|javascript:|<\s*image|<\s*use\b|@import|url\(\s*['\"]?\s*http|"
                     r"href\s*=\s*['\"]\s*(?!#)|<\s*iframe|<\s*style[^>]*>[^<]*@font-face", re.I)


def compile_snippet(lang, code):
    d = tempfile.mkdtemp(prefix="cg-guide-")
    try:
        if lang == "python":
            try:
                ast.parse(code, feature_version=(3, 8))
                m = PY39.search(code)
                return "uses %r, newer than Python 3.8 (the judge's version)" % m.group(0) if m else None
            except SyntaxError as e:
                return "line %s: %s" % (e.lineno, e.msg)
        if lang == "javascript":
            m = JS_NEW.search(code)
            if m:
                return "uses %r, newer than Node.js 12 (the judge's version)" % m.group(0)
            open(os.path.join(d, "s.js"), "w").write(code)
            with judge.slot():
                r = subprocess.run(["node", "--check", "s.js"], cwd=d, capture_output=True, text=True)
            return None if r.returncode == 0 else r.stderr[-1500:]
        if lang == "java":
            src = code if re.search(r"\bclass\s+Main\b", code) else \
                "import java.util.*;\nimport java.io.*;\n\npublic class Main {\n" + code + "\n    public static void main(String[] a) {}\n}\n"
            if "import java.util" not in src:
                src = "import java.util.*;\nimport java.io.*;\n" + src
            open(os.path.join(d, "Main.java"), "w").write(src)
            with judge.slot():
                r = subprocess.run(["javac", "--release", "13", "-nowarn", "-Xlint:-options", "Main.java"], cwd=d, capture_output=True, text=True)
            return None if r.returncode == 0 else r.stderr[-1500:]
        if lang == "cpp":
            src = "#include <bits/stdc++.h>\nusing namespace std;\n" + code + "\n"
            open(os.path.join(d, "s.cpp"), "w").write(src)
            with judge.slot():
                r = subprocess.run(["g++", "-std=gnu++14", "-fsyntax-only", "-w", "s.cpp"], cwd=d, capture_output=True, text=True)
            return None if r.returncode == 0 else r.stderr[-1500:]
    finally:
        subprocess.run(["rm", "-rf", d])


def check_topic(tdir):
    errors = []
    base = os.path.join(BANK, tdir)
    keys = [d for d in os.listdir(base) if os.path.isfile(os.path.join(base, d, "problem.json"))]
    gpath = os.path.join(base, "guide.json")
    if not os.path.isfile(gpath):
        return ["guide.json is missing"]
    try:
        guide = json.load(open(gpath, encoding="utf-8"))
    except ValueError as e:
        return ["guide.json is not valid JSON: %s" % e]
    if not isinstance(guide, list) or not 8 <= len(guide) <= 40:
        errors.append("a guide has 8 to 40 slides")
        guide = guide if isinstance(guide, list) else []
    last = 0
    practiced = set()
    for i, s in enumerate(guide, 1):
        where = "slide %d (%s)" % (i, s.get("title") if isinstance(s, dict) else "?")
        if not isinstance(s, dict):
            errors.append(where + ": not an object")
            continue
        unknown = set(s) - {"level", "tag", "title", "points", "code", "visual", "pattern", "problems"}
        if unknown:
            errors.append(where + ": unknown fields %s" % sorted(unknown))
        if s.get("level") not in LEVELS:
            errors.append(where + ": level is Beginner, Intermediate or Advanced")
        else:
            lv = LEVELS.index(s["level"])
            if lv < last:
                errors.append(where + ": levels go Beginner -> Intermediate -> Advanced")
            last = max(last, lv)
        if s.get("tag") not in TAGS:
            errors.append(where + ": tag is one of %s" % sorted(TAGS))
        if not isinstance(s.get("title"), str) or not 3 <= len(s["title"]) <= 90:
            errors.append(where + ": title 3-90 characters")
        pts = s.get("points")
        if not isinstance(pts, list) or not 1 <= len(pts) <= 8 or not all(isinstance(p, str) and 3 <= len(p) <= 400 for p in pts):
            errors.append(where + ": 1-8 points of 3-400 characters")
        code = s.get("code")
        if code is not None:
            if not isinstance(code, dict) or set(code) != set(LANGS):
                errors.append(where + ": code has exactly python, javascript, java, cpp")
            else:
                for lang in LANGS:
                    if not isinstance(code[lang], str) or not code[lang].strip() or len(code[lang]) > 4000:
                        errors.append(where + ": %s code is empty or longer than 4000 characters" % lang)
                        continue
                    why = compile_snippet(lang, code[lang])
                    if why:
                        errors.append(where + ": %s code does not compile:\n%s" % (lang, why))
        vis = s.get("visual")
        if vis is not None:
            svg = vis.get("svg") if isinstance(vis, dict) else None
            if not isinstance(svg, str) or not svg.lstrip().startswith("<svg") or not svg.rstrip().endswith("</svg>"):
                errors.append(where + ": visual.svg is one <svg>...</svg> element")
            else:
                if len(svg.encode()) > 12_000:
                    errors.append(where + ": the SVG is %d bytes; at most 12000" % len(svg.encode()))
                if "viewBox" not in svg:
                    errors.append(where + ": the SVG needs a viewBox")
                if 'xmlns="http://www.w3.org/2000/svg"' not in svg:
                    errors.append(where + ': the SVG needs xmlns="http://www.w3.org/2000/svg" (it is shown as an image)')
                m = SVG_BAD.search(svg)
                if m:
                    errors.append(where + ": the SVG contains %r (not allowed)" % m.group(0))
                try:
                    import xml.dom.minidom
                    xml.dom.minidom.parseString(svg)
                except Exception as e:
                    errors.append(where + ": the SVG is not well-formed XML: %s" % e)
            if not isinstance(vis, dict) or not isinstance(vis.get("caption"), str) or not vis["caption"].strip():
                errors.append(where + ": visual.caption is required (it is also the image's alt text)")
        probs = s.get("problems")
        if probs is not None:
            if not isinstance(probs, list) or any(p not in keys for p in probs):
                errors.append(where + ": problems must be keys of this topic's problems: %s" % [p for p in (probs or []) if p not in keys])
            else:
                practiced.update(probs)
    if not any(s.get("visual") for s in guide if isinstance(s, dict)):
        errors.append("the guide has no visuals")
    missing = set(keys) - practiced
    if missing:
        errors.append("problems not linked from any slide's 'problems': %s" % sorted(missing))

    rpath = os.path.join(base, "roadmap.json")
    if not os.path.isfile(rpath):
        errors.append("roadmap.json is missing")
    else:
        rm = json.load(open(rpath, encoding="utf-8")).get("problems", {})
        if set(rm) != set(keys):
            errors.append("roadmap.json must list every problem once: missing %s, unknown %s" % (sorted(set(keys) - set(rm)), sorted(set(rm) - set(keys))))
        orders = sorted(v.get("order") for v in rm.values() if isinstance(v, dict))
        if orders != list(range(1, len(rm) + 1)):
            errors.append("roadmap.json orders must be 1..%d, each once" % len(rm))
        if any(not isinstance(v, dict) or not isinstance(v.get("pattern"), str) or not v["pattern"].strip() for v in rm.values()):
            errors.append("roadmap.json: every problem needs a pattern")
        patterns = {s.get("pattern") for s in guide if isinstance(s, dict) and s.get("pattern")}
        unknown = {v.get("pattern") for v in rm.values() if isinstance(v, dict)} - patterns
        if unknown:
            errors.append("roadmap.json patterns that no slide teaches (set 'pattern' on the slide that teaches it): %s" % sorted(unknown))
    tj = json.load(open(os.path.join(base, "topic.json"), encoding="utf-8"))
    if not isinstance(tj.get("summary"), str) or not 3 <= len(tj["summary"]) <= 300:
        errors.append("topic.json summary 3-300 characters")
    return errors


def main():
    only = sys.argv[1:]
    bad = 0
    for tdir in sorted(os.listdir(BANK)):
        if not os.path.isfile(os.path.join(BANK, tdir, "topic.json")):
            continue
        key = json.load(open(os.path.join(BANK, tdir, "topic.json")))["key"]
        if only and tdir not in only and key not in only:
            continue
        errs = check_topic(tdir)
        print(("ok   " if not errs else "FAIL ") + tdir)
        for e in errs:
            print("   - " + e.replace("\n", "\n     "))
        bad += bool(errs)
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
