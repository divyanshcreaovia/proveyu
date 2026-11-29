#!/usr/bin/env python3
"""
End-to-end test of Code ground against the running backend and the real judge (Judge0):

  python3 scripts/e2e_code_ground_test.py [http://localhost:8080] [--only topic-or-problem ...] [--students 24] [--skip-bank]

Needs: the backend (dev profile, APP_DEV_EXPOSE_TOKENS=true) with the problem bank imported (scripts/codeground-bank/sql), a
reachable Judge0, and the built bank (scripts/codeground-bank/build) to know the expected results. Admin login from ADMIN_EMAIL /
ADMIN_PASSWORD, else ADMIN_BOOTSTRAP_EMAIL / ADMIN_BOOTSTRAP_PASSWORD of Backend/.env.

1. Setup: a new college (registered, verified, approved by the admin), a branch and N students who set their password by OTP.
2. Content: the overview, every guide, every problem page (counts, limits, starters) match the bank.
3. Every problem, through the real API and judge: the C++ and the Python reference solutions are ACCEPTED on all tests; the
   naive solution (where the bank has one) gets TIME_LIMIT; the empty Java and JavaScript starters compile and run.
4. Security: roles, other students' data, hidden tests never shown, size limits, rate limit, malicious programs in the sandbox,
   fake answer markers, safe guide pictures.
"""
import argparse
import concurrent.futures as cf
import json
import os
import re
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
ap.add_argument("--only", nargs="*", default=[])
ap.add_argument("--students", type=int, default=24)
ap.add_argument("--skip-bank", action="store_true", help="only setup, content and security")
ARGS = ap.parse_args()
BASE = ARGS.base.rstrip("/")
RUN = uuid.uuid4().hex[:6]
G = "/api/v1/college/student/code-ground"
RATE = float(os.environ.get("CODE_RUN_RATE_LIMIT_SECONDS", "5")) + 0.3

lock = threading.Lock()
passed, failed, warned = 0, 0, 0
failures = []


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


def call(method, path, body=None, token=None, timeout=180):
    """The auth endpoints are rate limited per address (brute-force protection): wait and try again, as a person would."""
    for _ in range(6):
        s, r = _call(method, path, body, token, timeout)
        if s == 429 and isinstance(r, dict) and r.get("errorCode") == "RATE_LIMIT_EXCEEDED":
            note("auth rate limit reached (brute-force protection works): waiting 61 s")
            time.sleep(61)
            continue
        return s, r
    return s, r


def _call(method, path, body=None, token=None, timeout=180):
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


def check(name, cond, detail=""):
    global passed, failed
    with lock:
        if cond:
            passed += 1
        else:
            failed += 1
            failures.append("%s  %s" % (name, str(detail)[:400]))
            print("  FAIL  %s  %s" % (name, str(detail)[:400]), flush=True)
    return cond


def note(msg):
    print("  " + msg, flush=True)


# ------------------------------------------------------------------------------------------------------------------- setup

def admin_token():
    s, r = call("POST", "/api/v1/auth/login", {"email": ADMIN[0], "password": ADMIN[1]})
    check("admin login", s == 200, r)
    return r["data"]["token"]


def setup(n):
    print("== Setup (run %s)" % RUN, flush=True)
    domain = "cg%s.edu.in" % RUN
    email = "tpo@" + domain
    s, r = call("POST", "/api/v1/college/auth/register", {
        "collegeName": "E2E Code Ground College %s" % RUN, "aicteCode": "AICTE-CG-%s" % RUN, "university": "Mumbai University",
        "city": "Navi Mumbai", "state": "Maharashtra", "emailDomain": domain, "tpoName": "TPO CG",
        "tpoPhone": "9" + str(int(time.time() * 1000))[-9:], "tpoEmail": email, "password": "Secret123", "acceptTerms": True})
    check("register college", s == 201, r)
    call("POST", "/api/v1/auth/verify-email", {"token": r["data"]["devVerificationToken"]})
    s, r = call("POST", "/api/v1/auth/login", {"email": email, "password": "Secret123"})
    check("TPO login", s == 200, r)
    tpo = r["data"]["token"]
    adm = admin_token()
    if r["data"].get("collegeApprovalStatus") == "PENDING":
        s, r = call("GET", "/api/v1/admin/colleges?status=PENDING", token=adm)
        college = next(c for c in r["data"] if c.get("tpoEmail") == email)
        s, _ = call("POST", "/api/v1/admin/colleges/%s/decision" % college["collegeId"], {"status": "APPROVED", "note": "code ground e2e"}, adm)
        check("admin approves the college", s == 200)
    s, r = call("POST", "/api/v1/college/settings/branches", {"code": "CSE", "name": "Computer Science"}, tpo)
    check("create branch", s in (200, 201), r)
    branch = r["data"]["id"]
    students = []
    year = time.localtime().tm_year + 1
    for i in range(n):
        se = "s%02d.%s@%s" % (i, RUN, domain)
        s, r = call("POST", "/api/v1/college/students", {
            "rollNumber": "CG%s%02d" % (RUN, i), "firstName": "Coder", "lastName": "No%d" % i, "email": se, "phone": "90000%05d" % i,
            "branchId": branch, "batchYear": year, "cgpa": 8.0, "tenthPercent": 85, "twelfthPercent": 85, "activeBacklogs": 0, "gapYears": 0,
            "skills": ["Java"]}, tpo)
        check("create student %d" % i, s == 201, r)
        s, r = call("POST", "/api/v1/auth/forgot-password", {"email": se})
        otp = (r.get("data") or {}).get("devOtp")
        call("POST", "/api/v1/auth/reset-password", {"email": se, "resetToken": otp, "newPassword": "Student123"})
        s, r = call("POST", "/api/v1/auth/login", {"email": se, "password": "Student123"})
        check("student %d login" % i, s == 200 and r["data"]["role"] == "CANDIDATE", r)
        students.append(Student(r["data"]["token"], se))
    return tpo, adm, students


class Student:
    """One student; Run and Submit each wait for the rate limit, like a person clicking."""

    def __init__(self, token, email):
        self.token, self.email = token, email
        self.last = {"run": 0.0, "submit": 0.0}

    def act(self, kind, key, body):
        for attempt in range(40):
            wait = self.last[kind] + RATE - time.time()
            if wait > 0:
                time.sleep(wait)
            self.last[kind] = time.time()
            s, r = call("POST", "%s/problems/%s/%s" % (G, key, kind), body, self.token, timeout=300)
            if s == 429:
                time.sleep(2)
                continue
            if s == 503:  # judge busy: back off, as a student would try again
                time.sleep(min(30, 5 + attempt * 2))
                continue
            return s, r
        return s, r


# ------------------------------------------------------------------------------------------------------------------ content

def load_bank():
    bank = {}
    for tdir in sorted(os.listdir(os.path.join(BANKDIR, "build"))):
        for f in sorted(os.listdir(os.path.join(BANKDIR, "build", tdir))):
            b = json.load(open(os.path.join(BANKDIR, "build", tdir, f), encoding="utf-8"))
            b["_dir"] = os.path.join(BANKDIR, "bank", tdir, b["key"])
            bank[b["key"]] = b
    return bank


def content(student, bank):
    print("== Content", flush=True)
    s, r = call("GET", G, token=student.token)
    ov = r["data"]
    keys = [p["key"] for t in ov["topics"] for p in t["problems"]]
    check("overview lists every bank problem", set(bank) <= set(keys), sorted(set(bank) - set(keys))[:10])
    check("16 topics in roadmap order", [t["key"] for t in ov["topics"]][:16] == [
        "basics", "math-bits", "arrays", "strings", "hashing", "sliding-window-two-pointers", "searching-sorting", "recursion-backtracking",
        "linked-list", "stack-queue", "trees", "heap-priority-queue", "tries", "greedy", "graphs", "dynamic-programming"],
          [t["key"] for t in ov["topics"]])
    svg_bad = re.compile(r"<\s*script|\son\w+\s*=|javascript:|<\s*foreignObject|href\s*=\s*['\"]\s*(?!#)", re.I)
    pictures = 0
    for t in ov["topics"]:
        s, g = call("GET", "%s/topics/%s/guide" % (G, t["key"]), token=student.token)
        slides = g["data"]["slides"]
        check("guide %s loads" % t["key"], s == 200 and len(slides) >= 8)
        for sl in slides:
            if sl.get("visual"):
                pictures += 1
                check("guide %s picture is safe" % t["key"], not svg_bad.search(sl["visual"]["svg"]), sl["title"])
            for k in sl.get("problems") or []:
                check("guide %s links a real problem" % t["key"], k in keys, k)
    note("guides: %d topics, %d pictures" % (len(ov["topics"]), pictures))
    mism = 0
    for key, b in bank.items():
        s, r = call("GET", "%s/problems/%s" % (G, key), token=student.token)
        p = r.get("data") or {}
        ok = (s == 200 and p.get("testCount") == len(b["tests"]) and p.get("hiddenCount") == len(b["hiddenTests"])
              and p.get("timeLimitMs") == b["timeLimitMs"] and p.get("starters") == b["starters"] and "hiddenTests" not in p
              and p.get("limits", {}).get("cpp") == b["timeLimitMs"])
        mism += not ok
        check("problem page %s matches the bank" % key, ok, {k: p.get(k) for k in ("testCount", "hiddenCount", "timeLimitMs")})
    note("problem pages: %d checked, %d mismatches" % (len(bank), mism))


# -------------------------------------------------------------------------------------------------------------------- bank

def program(b, lang, file):
    path = os.path.join(b["_dir"], file)
    return harness.program(lang, b["args"], b["returnType"], b.get("cycle", False), b.get("answerOrder"), open(path, encoding="utf-8").read())


def judge_problem(st, b):
    key, total = b["key"], len(b["tests"]) + len(b["hiddenTests"])
    out = {}
    for lang, file in (("cpp", "solution.cpp"), ("python", "solution.py")):
        s, r = st.act("submit", key, {"language": lang, "code": program(b, lang, file)})
        d = r.get("data") or {}
        out[lang] = d.get("verdict")
        bad = next((c for c in d.get("cases", []) if not c.get("passed")), None)
        check("%s %s reference ACCEPTED" % (key, lang), s == 200 and d.get("verdict") == "ACCEPTED" and d.get("passedCount") == total,
              (s, d.get("verdict"), d.get("passedCount"), total, (d.get("compileError") or "")[:200], bad and (bad.get("status"), bad.get("error")),
               r.get("message")))
    if os.path.exists(os.path.join(b["_dir"], "naive.cpp")):
        s, r = st.act("submit", key, {"language": "cpp", "code": program(b, "cpp", "naive.cpp")})
        d = r.get("data") or {}
        out["naive"] = d.get("verdict")
        check("%s naive solution TIME_LIMIT" % key, s == 200 and d.get("verdict") == "TIME_LIMIT", (s, d.get("verdict"), d.get("passedCount"), total))
    for lang in ("java", "javascript"):
        s, r = st.act("run", key, {"language": lang, "code": b["starters"][lang], "input": b["tests"][0]["input"]})
        d = r.get("data") or {}
        out[lang] = "ok" if s == 200 and not d.get("compileError") and not d.get("error") and not d.get("timedOut") else "bad"
        check("%s %s starter compiles and runs" % (key, lang), out[lang] == "ok", (s, (d.get("compileError") or "")[:300], (d.get("error") or "")[:300]))
    return key, out


def run_bank(students, bank):
    keys = [k for k, b in bank.items() if not ARGS.only or k in ARGS.only or b["topicKey"] in ARGS.only]
    print("== Every problem on the real judge: %d problems, %d students" % (len(keys), len(students)), flush=True)
    queues = [keys[i::len(students)] for i in range(len(students))]
    done = [0]
    started = time.time()

    def work(i):
        res = []
        for k in queues[i]:
            res.append(judge_problem(students[i], bank[k]))
            with lock:
                done[0] += 1
                if done[0] % 25 == 0 or done[0] == len(keys):
                    print("  ... %d/%d problems judged (%.0f s)" % (done[0], len(keys), time.time() - started), flush=True)
        return res

    with cf.ThreadPoolExecutor(len(students)) as ex:
        results = [r for rs in ex.map(work, range(len(students))) for r in rs]
    naive = sum(1 for _, o in results if "naive" in o)
    note("judged %d problems: C++ accepted %d, Python accepted %d, naive TLE %d of %d, Java starters ok %d, JS starters ok %d" % (
        len(results), sum(o.get("cpp") == "ACCEPTED" for _, o in results), sum(o.get("python") == "ACCEPTED" for _, o in results),
        sum(o.get("naive") == "TIME_LIMIT" for _, o in results), naive, sum(o.get("java") == "ok" for _, o in results),
        sum(o.get("javascript") == "ok" for _, o in results)))


# ---------------------------------------------------------------------------------------------------------------- security

def security(tpo, adm, a, b_student, bank):
    print("== Security", flush=True)
    key = "two-sum"
    tb = bank[key]
    s, _ = call("GET", G)
    check("no token: 401", s == 401, s)
    s, _ = call("GET", G, token=tpo)
    check("college staff cannot use the student code ground: 403", s == 403, s)
    s, _ = call("GET", "/api/v1/admin/code-ground", token=a.token)
    check("student cannot open the admin code ground: 403", s == 403, s)
    s, _ = call("GET", "/api/v1/admin/code-ground", token=tpo)
    check("college staff cannot open the admin code ground: 403", s == 403, s)
    s, _ = call("POST", "/api/v1/admin/code-ground/problems/%s/unpublish" % key, token=a.token)
    check("student cannot unpublish a problem", s in (401, 403), s)
    s, r = call("GET", "%s/problems/%s" % (G, key), token=a.token)
    body = json.dumps(r)
    hidden_leak = any(h["output"] in body and len(h["output"]) > 12 for h in tb["hiddenTests"][:20]) or "hiddenTests\": [{" in body
    check("problem page carries no hidden test", not hidden_leak and "solution" not in r.get("data", {}))

    # a submission, then another student asks for it
    wrong = harness.program("python", tb["args"], tb["returnType"], solution="def solve(nums, target):\n    return [0, 0]\n")
    s, r = a.act("submit", key, {"language": "python", "code": wrong})
    d = r.get("data") or {}
    check("wrong answer is WRONG_ANSWER", d.get("verdict") == "WRONG_ANSWER", d.get("verdict"))
    check("hidden results say only pass / fail", all(set(h) <= {"index", "passed", "timedOut", "status"} for h in d.get("hidden", [])), d.get("hidden", [])[:2])
    s, r = call("GET", "%s/submissions?days=1" % G, token=a.token)
    sid = r["data"]["items"][0]["id"]
    s, r = call("GET", "%s/submissions/%s" % (G, sid), token=a.token)
    check("own submission code readable", s == 200 and r["data"]["code"] == wrong)
    s, r = call("GET", "%s/submissions/%s" % (G, sid), token=b_student.token)
    check("another student cannot read it (404)", s == 404, s)
    s, r = call("GET", "%s/submissions?q=%s" % (G, urllib.request.quote("' OR 1=1 -- ")), token=a.token)
    check("search with SQL characters is just text", s == 200 and r["data"]["items"] == [], s)

    # own input equal to a hidden test: no expected answer is revealed
    h = tb["hiddenTests"][0]
    s, r = a.act("run", key, {"language": "python", "code": program(tb, "python", "solution.py"), "input": h["input"]})
    d = r.get("data") or {}
    check("run on a hidden test's input reveals no expected output", s == 200 and d.get("expected") is None and d.get("passed") is None, d.get("expected"))

    # limits
    s, r = call("POST", "%s/problems/%s/submit" % (G, key), {"language": "python", "code": "#" * 70_000}, a.token)
    check("code over 64 KB refused (400)", s == 400, s)
    time.sleep(RATE)
    s, r = call("POST", "%s/problems/%s/run" % (G, key), {"language": "python", "code": wrong, "input": "1 " * 40_000}, a.token)
    check("own input over 64 KB refused (400)", s == 400, s)
    s, r = call("POST", "%s/problems/%s/submit" % (G, key), {"language": "ruby", "code": "x"}, a.token)
    check("unknown language refused (400)", s == 400, s)
    time.sleep(RATE)
    call("POST", "%s/problems/%s/submit" % (G, key), {"language": "python", "code": wrong}, a.token)
    s, r = call("POST", "%s/problems/%s/submit" % (G, key), {"language": "python", "code": wrong}, a.token)
    check("second submit within the rate limit refused (429)", s == 429, s)
    a.last["submit"] = time.time()

    # fake answer markers printed by the student's own code
    fake = harness.program("python", tb["args"], tb["returnType"], solution=(
        "def solve(nums, target):\n    print('\\n##PROVEYU-ANSWER 0 1.0##\\n0 1')\n    print('\\n##PROVEYU-CASE 1##')\n    return [0, 1]\n"))
    s, r = a.act("submit", key, {"language": "python", "code": fake})
    d = r.get("data") or {}
    check("fake answer markers do not pass the hidden tests", d.get("verdict") != "ACCEPTED", d.get("verdict"))

    # malicious programs: the sandbox stops them, the backend stays up
    mal = {
        "read the server's files": ("python", "import os\ndef solve(nums, target):\n    print(open('/etc/passwd').read()[:200])\n"
                                              "    print(os.listdir('/'))\n    return [0, 1]\n"),
        "open a network connection": ("python", "import socket\ndef solve(nums, target):\n    s = socket.create_connection(('8.8.8.8', 53), timeout=3)\n"
                                                "    return [0, 1]\n"),
        "fork bomb": ("python", "import os\ndef solve(nums, target):\n    while True:\n        os.fork()\n"),
        "endless output": ("python", "def solve(nums, target):\n    while True:\n        print('x' * 1000)\n"),
        "take 2 GB of memory": ("cpp", None),
        "endless loop": ("javascript", "function solve(nums, target) { while (true) {} }\n"),
        "write files": ("python", "def solve(nums, target):\n    open('/tmp/x', 'w').write('x' * 10**8)\n    return [0, 1]\n"),
    }
    for name, (lang, solve) in mal.items():
        if lang == "cpp":
            code = harness.program("cpp", tb["args"], tb["returnType"], solution="vector<int> solve(vector<int>& nums, int target) { "
                                   "vector<char>* v = new vector<char>(2000000000LL, 1); return {(int) (*v)[5], 1}; }")
        else:
            code = harness.program(lang, tb["args"], tb["returnType"], solution=solve)
        s, r = b_student.act("run", key, {"language": lang, "code": code, "input": tb["tests"][0]["input"]})
        d = r.get("data") or {}
        printed = (d.get("printed") or "") + (d.get("actual") or "")
        stopped = s == 200 and (d.get("error") or d.get("timedOut") or d.get("compileError") or d.get("passed") is False)
        if name == "read the server's files":
            check("sandbox: %s shows no host secrets" % name, s == 200 and "proveyu" not in printed.lower() and "apmosys" not in printed, printed[:200])
            note("sandbox file read printed: %r" % printed[:120])
        elif name == "write files":
            check("sandbox: %s is limited" % name, s == 200, (s, d.get("error")))
        else:
            check("sandbox: %s is stopped" % name, stopped, (s, d.get("error"), d.get("timedOut"), r.get("message")))
        note("%-26s -> %s" % (name, (d.get("error") or ("time limit" if d.get("timedOut") else d.get("actual")) or r.get("message") or "")[:90].replace("\n", " ")))
    s, r = call("GET", "/actuator/health")
    check("backend still healthy after the attacks", s == 200 and "UP" in json.dumps(r), r)


def main():
    bank = load_bank()
    tpo, adm, students = setup(max(2, ARGS.students))
    s, r = call("GET", "/api/v1/admin/code-ground", token=adm)
    data = r.get("data")
    topics = data if isinstance(data, list) else (data or {}).get("topics", [])
    published = sum(1 for t in topics for p in t["problems"] if p["status"] == "PUBLISHED" and p["key"] in bank)
    check("admin catalogue shows every bank problem published", published == len(bank), published)
    content(students[0], bank)
    security(tpo, adm, students[0], students[1], bank)
    if not ARGS.skip_bank:
        run_bank(students, bank)
    print("\n== %d passed, %d failed (run %s)" % (passed, failed, RUN))
    if failures:
        print("Failures:")
        for f in failures[:80]:
            print("  - " + f)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
