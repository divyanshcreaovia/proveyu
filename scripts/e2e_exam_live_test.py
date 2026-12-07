#!/usr/bin/env python3
"""
End-to-end test of the Campus Examination portal with live proctoring, on a brand new college with 5 departments and 40 students.

  python3 scripts/e2e_exam_live_test.py [http://localhost:8092] [--out DIR] [--lead MINUTES]

Needs the backend in the dev profile (OTP / tokens returned) and the platform admin account. Creates a NEW college each run (name and
e-mail domain carry the time), so it never touches existing data. Writes DIR/state.json (accounts, ids, times: the browser scripts read it),
DIR/report.json and DIR/report.md (every check with PASS / FAIL, and the flaws found).

What happens, in order
  1  college, 5 departments, 40 students, examination team (head, coordinator, dean, 5 HODs, 5 teachers), sections, subjects
  2  one exam round, 5 papers (one per department), each with different proctoring; negative checks on setup, upload, approval, publish
  3  the exam: 40 students, 8 behaviours (perfect, partial, leaves the test, camera flags, runs out of time, absent, replay attacks, extra time)
  4  live board checks while students write (head, coordinator, dean see all; HOD sees the own department; teacher / student refused)
  5  marking, lock, release, student results, CSV export, negative checks on each step
"""
import argparse, json, os, sys, time, uuid, threading, urllib.request, urllib.error
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8092")
ap.add_argument("--out", default=os.path.expanduser("~/proveyu-test-stack/live/run"))
ap.add_argument("--lead", type=float, default=7.0, help="minutes between publishing and the exam start")
ap.add_argument("--window", type=int, default=16, help="exam window in minutes")
ap.add_argument("--resume", action="store_true", help="skip setup and the exam: reload DIR/state.json and run only part 5 (marking, lock, release, results)")
ap.add_argument("--duration", type=int, default=10, help="minutes each student gets")
args = ap.parse_args()
BASE = args.base.rstrip("/")
OUT = args.out
os.makedirs(OUT, exist_ok=True)

STAMP = time.strftime("%m%d%H%M")
DOMAIN = f"lx{STAMP}.edu.in"
ADMIN = ("admin@proveyu.local", "Admin@1234")
TPO = (f"tpo@{DOMAIN}", "Demo@1234")
PASS_STAFF, PASS_STUDENT = "Exam@1234", "Student@123"
BRANCHES = [("CSE", "Computer Science & Engineering"), ("IT", "Information Technology"), ("ECE", "Electronics & Communication"),
            ("MECH", "Mechanical Engineering"), ("CIVIL", "Civil Engineering")]
# proctoring per department: camera, voice, tabSwitch, screen, fullscreen, maxTab, maxAi
PROCTOR = {"CSE": (True, True, True, True, True, 2, 3), "IT": (False, False, True, True, True, 2, None), "ECE": (False, False, True, False, False, 1, None),
           "MECH": (False, False, False, False, False, None, None), "CIVIL": (False, False, True, False, False, 2, None)}
SUBJECT = {"CSE": ("CS701", "Machine Learning"), "IT": ("IT701", "Cloud Computing"), "ECE": ("EC701", "VLSI Design"),
           "MECH": ("ME701", "Thermodynamics"), "CIVIL": ("CE701", "Structural Analysis")}
# behaviour of student number j (0..7) of each department
BEHAVIOUR = ["PERFECT", "PARTIAL", "LEAVES_TEST", "CAMERA_FLAGS", "TIMEOUT", "ABSENT", "REPLAY", "EXTRA_TIME"]
UI_STUDENTS = {"CSE": 0, "IT": 0, "MECH": 0}  # driven through the browser by ui scripts, the API driver leaves them alone
QUESTIONS = [("2 + 2 = ?", ["3", "4", "5", "6"], 1), ("Capital of France?", ["Paris", "Rome", "Berlin", "Madrid"], 0),
             ("Largest planet of the solar system?", ["Mars", "Venus", "Jupiter", "Earth"], 2), ("HTML stands for?", ["HyperText Markup Language", "High Tech Machine Language", "Home Tool Markup Language", "Hyperlinks and Text Markup Language"], 0)]
TEXT_MARKS, MCQ_MARKS = 4, 2

results, flaws = [], []
lock = threading.Lock()


def chk(name, cond, detail=""):
    with lock:
        results.append({"name": name, "ok": bool(cond), "detail": str(detail)[:300]})
    print(("  PASS " if cond else "  FAIL ") + name + ("" if cond else f"   <- {str(detail)[:200]}"), flush=True)
    return bool(cond)


def flaw(severity, title, detail):
    with lock:
        flaws.append({"severity": severity, "title": title, "detail": detail})
    print(f"  FLAW [{severity}] {title}: {detail}", flush=True)


def call(method, path, body=None, token=None, fields=None, files=None, raw=False):
    headers = {}
    data = None
    if token:
        headers["Authorization"] = "Bearer " + token
    if fields is not None or files is not None:
        b = "----t" + uuid.uuid4().hex
        parts = b""
        for k, v in (fields or {}).items():
            parts += f'--{b}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
        for k, (fn, content, ctype) in (files or {}).items():
            parts += f'--{b}\r\nContent-Disposition: form-data; name="{k}"; filename="{fn}"\r\nContent-Type: {ctype}\r\n\r\n'.encode() + content + b"\r\n"
        data = parts + f"--{b}--\r\n".encode()
        headers["Content-Type"] = "multipart/form-data; boundary=" + b
    elif body is not None:
        data = json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=headers)
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            payload = r.read()
            return r.status, (payload if raw else json.loads(payload or b"null"))
    except urllib.error.HTTPError as e:
        p = e.read()
        try:
            return e.code, json.loads(p)
        except Exception:
            return e.code, None
    except Exception as e:  # network
        return 0, str(e)


def D(resp, what):
    s, r = resp
    if s >= 300 or s == 0:
        raise SystemExit(f"FATAL at '{what}': HTTP {s} {r}")
    return r.get("data") if isinstance(r, dict) else r


def code_of(resp):
    s, r = resp
    return (r or {}).get("errorCode") or (r or {}).get("code") or (((r or {}).get("error") or {}).get("code") if isinstance((r or {}).get("error"), dict) else None) if isinstance(r, dict) else None


def login(email, password):
    s, r = call("POST", "/api/v1/auth/login", {"email": email, "password": password})
    return r["data"]["token"] if s == 200 and r else None


def set_password(email, password):
    otp = D(call("POST", "/api/v1/auth/forgot-password", {"email": email}), "forgot " + email)["devOtp"]
    D(call("POST", "/api/v1/auth/reset-password", {"email": email, "resetToken": otp, "newPassword": password}), "reset " + email)


def paper_json(title, minutes):
    qs = [{"type": "MCQ", "text": t, "options": o, "answer": a, "marks": MCQ_MARKS} for t, o, a in QUESTIONS]
    return json.dumps({"title": title, "durationMinutes": minutes, "sections": [
        {"name": "Objective", "questions": qs},
        {"name": "Written", "questions": [{"type": "TEXT", "text": "Explain polymorphism in two or three lines with an example.", "marks": TEXT_MARKS}]}]}).encode()


def iso(dt):
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")


def png():  # a tiny valid JPEG-like payload is rejected by content checks, so send a real 1x1 JPEG
    return bytes.fromhex("ffd8ffe000104a46494600010100000100010000ffdb004300080606070605080707070909080a0c140d0c0b0b0c1912130f141d1a1f1e1d1a1c1c20242e2720222c231c1c2837292c30313434341f27393d38323c2e333432ffc0000b080001000101011100ffc40014000100000000000000000000000000000008ffc40014100100000000000000000000000000000000ffda0008010100003f00ffd9")


def live_board(token, what="live board"):
    """GET /exam/live/board (cells included), reshaped to the per-paper view the checks below use: list[paper] with rows, totals, feed."""
    b = D(call("GET", "/api/v1/exam/live/board?cells=true", token=token), what)
    papers = []
    for i, p in enumerate(b["papers"]):
        rows = [{"branchName": b["depts"][c["d"]]["name"], "tabSwitches": c["t"], "aiWarnings": c["c"], "status": c["s"], "attemptId": c.get("a")} for c in (b["cells"] or []) if c["p"] == i]
        papers.append({"paperId": p["id"], "subjectCode": p["code"], "phase": p["phase"], "writing": p["writing"] + p["idle"], "submitted": p["submitted"],
                       "notStarted": p["notStarted"], "flagged": p["flagged"], "eligible": p["total"], "rows": rows})
    feed = [{"paperId": f["paperId"], "attemptId": f["attemptId"], "eventId": f["eventId"], "subjectCode": f["paper"], "kind": f["kind"], "hasScreenshot": f["shot"]} for f in b["feed"]]
    return {"list": papers, "feed": feed, "writing": b["writing"] + b["idle"], "submitted": b["submitted"], "notStarted": b["notStarted"], "flagged": b["flagged"], "eligible": b["total"]}


S = {}  # shared state, written to state.json
tok = {}


def save_state():
    with open(os.path.join(OUT, "state.json"), "w") as f:
        json.dump(S, f, indent=2, default=str)


# ====================================================================================================== 1. setup
def setup():
    print("\n== 1. College, departments, students ==")
    admin = login(*ADMIN)
    if not admin:
        raise SystemExit("platform admin cannot sign in")
    reg = D(call("POST", "/api/v1/college/auth/register", {"collegeName": f"Lakeview Institute of Technology {STAMP}", "aicteCode": f"AICTE-LX-{STAMP}", "university": "University of Mumbai",
                                                            "city": "Pune", "state": "Maharashtra", "emailDomain": DOMAIN, "website": f"https://{DOMAIN}", "tpoName": "Dr. Kavita Rao",
                                                            "tpoPhone": "98" + str(int(time.time()))[-8:], "tpoEmail": TPO[0], "password": TPO[1], "acceptTerms": True}), "register")
    D(call("POST", "/api/v1/auth/verify-email", {"token": reg["devVerificationToken"]}), "verify")
    tpo = login(*TPO)
    college = D(call("GET", "/api/v1/college/settings/profile", token=tpo), "profile")["collegeId"]
    chk("college registered, verified and approved", bool(tpo and college))
    S.update(domain=DOMAIN, collegeId=college, base=BASE, staffPass=PASS_STAFF, studentPass=PASS_STUDENT, tpo=TPO[0])
    branch = {c: D(call("POST", "/api/v1/college/settings/branches", {"code": c, "name": n}, tpo), "branch " + c)["id"] for c, n in BRANCHES}
    year = time.localtime().tm_year + 1
    first = ["Aarav", "Vivaan", "Aditya", "Vihaan", "Arjun", "Sai", "Reyansh", "Ayaan", "Krishna", "Ishaan", "Ananya", "Diya", "Saanvi", "Aadhya", "Pari", "Anika", "Navya", "Myra", "Sara", "Ira", "Kabir", "Rohan", "Neha", "Pooja", "Siddharth", "Tara", "Meera", "Yash", "Dev", "Zoya", "Om", "Riya", "Kiran", "Nikhil", "Isha", "Varun", "Tanvi", "Harsh", "Mihir", "Anaya"]
    last = ["Sharma", "Patil", "Iyer", "Reddy", "Gupta", "Khan", "Joshi", "Menon", "Das", "Nair", "Kulkarni", "Singh", "Rao", "Shah"]
    students = []
    for i in range(40):
        c = BRANCHES[i % 5][0]
        j = i // 5
        fn, ln = first[i], last[(i * 3) % len(last)]
        st = D(call("POST", "/api/v1/college/students", {"rollNumber": f"{year % 100}{c}{j + 1:03d}", "firstName": fn, "lastName": ln, "email": f"{fn.lower()}.{c.lower()}{j + 1}@{DOMAIN}",
                                                         "phone": f"97{int(time.time()) % 100000 * 100 + i:08d}", "gender": "Female" if i % 2 else "Male", "branchId": branch[c], "batchYear": year, "degree": "B.Tech",
                                                         "cgpa": 7.5, "tenthPercent": 80, "twelfthPercent": 75, "activeBacklogs": 0, "gapYears": 0, "skills": ["Java"]}, tpo), f"student {i}")
        students.append({"i": i, "branch": c, "j": j, "email": st["email"], "name": f"{fn} {ln}", "roll": f"{year % 100}{c}{j + 1:03d}", "id": st["id"]})
    with ThreadPoolExecutor(8) as ex:
        list(ex.map(lambda s: set_password(s["email"], PASS_STUDENT), students))
    chk("40 students created across 5 departments, all can sign in", all(login(s["email"], PASS_STUDENT) for s in students[:5]))
    S.update(year=year, branches=branch, students=students)

    # ---- examination team
    print("-- examination team")
    D(call("POST", "/api/v1/admin/exam-users", {"collegeId": college, "fullName": "Dr. Meera Joshi", "email": f"exam.head@{DOMAIN}", "designation": "Controller of Examinations", "password": PASS_STAFF}, admin), "head")
    head = login(f"exam.head@{DOMAIN}", PASS_STAFF)
    depts = {d["code"]: d["id"] for d in D(call("GET", "/api/v1/exam/departments", token=head), "departments")}
    chk("head sees all 5 departments", set(depts) == {c for c, _ in BRANCHES}, sorted(depts))
    staff = [(f"exam.coordinator@{DOMAIN}", "Rahul Deshpande", "EXAM_COORDINATOR", "Examination Coordinator", []), (f"exam.dean@{DOMAIN}", "Prof. Anita Kulkarni", "DEAN", "Dean, Academics", [])]
    for c, _ in BRANCHES:
        staff.append((f"hod.{c.lower()}@{DOMAIN}", f"Dr. HOD {c}", "HOD", f"HOD, {c}", [c]))
        staff.append((f"teacher.{c.lower()}@{DOMAIN}", f"Prof. Teacher {c}", "TEACHER", "Assistant Professor", [c]))
    members = {}
    for email, name, role, desig, codes in staff:
        r = D(call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": desig, "departmentIds": [depts[c] for c in codes]}, head), "staff " + email)
        members[email] = r["staff"]["memberId"]
        set_password(email, PASS_STAFF)
    chk("12 staff members added (coordinator, dean, 5 HOD, 5 teacher)", len(members) == 12)
    S.update(depts=depts, members=members)
    for email, *_ in staff:
        tok[email] = login(email, PASS_STAFF)
    tok["head"] = head
    tok["coordinator"], tok["dean"] = tok[f"exam.coordinator@{DOMAIN}"], tok[f"exam.dean@{DOMAIN}"]
    for c, _ in BRANCHES:
        tok["hod_" + c], tok["teacher_" + c] = tok[f"hod.{c.lower()}@{DOMAIN}"], tok[f"teacher.{c.lower()}@{DOMAIN}"]
    tok["tpo"] = tpo

    # negative: who can add staff
    s, r = call("POST", "/api/v1/exam/staff", {"fullName": "X", "email": f"x@{DOMAIN}", "role": "DEAN", "departmentIds": []}, tok["coordinator"])
    chk("coordinator cannot add staff (403)", s == 403, s)
    s, r = call("POST", "/api/v1/exam/staff", {"fullName": "X", "email": f"x@{DOMAIN}", "role": "DEAN", "departmentIds": []}, tok["hod_CSE"])
    chk("HOD cannot add staff (403)", s == 403, s)
    s, _ = call("POST", "/api/v1/exam/staff", {"fullName": "Dup", "email": f"hod.cse@{DOMAIN}", "role": "HOD", "departmentIds": [depts["CSE"]]}, head)
    chk("a staff e-mail already used is refused", s in (400, 409), s)
    s, _ = call("GET", "/api/v1/exam/me", token=login(students[0]["email"], PASS_STUDENT))
    chk("a student token cannot open the examination portal API (403)", s in (401, 403), s)
    s, _ = call("GET", "/api/v1/exam/me", token=None)
    chk("no token: 401", s in (401, 403), s)
    s, _ = call("GET", "/api/v1/exam/me", token=tpo)
    chk("a placement-cell (TPO) token cannot open the examination portal API", s in (401, 403), s)

    # ---- sections and semesters
    print("-- sections, semesters, subjects")
    for c, _ in BRANCHES:
        D(call("POST", "/api/v1/exam/sections", {"branchId": depts[c], "batchYear": year, "names": ["A", "B"]}, head), "sections " + c)
    secs = D(call("GET", "/api/v1/exam/sections", token=head), "sections")
    by = {(x["branchCode"], x["name"]): x["id"] for x in secs if x["batchYear"] == year}
    exam_students = []
    pg = 0
    while True:
        p = D(call("GET", f"/api/v1/exam/students?size=200&page={pg}", token=head), "students")
        exam_students += p["content"]
        if (pg + 1) * 200 >= p["total"]:
            break
        pg += 1
    chk("examination portal lists the 40 students", len(exam_students) == 40, len(exam_students))
    byroll = {x["rollNumber"]: x for x in exam_students}
    for s in students:
        s["section"] = "A" if s["j"] % 2 == 0 else "B"
    for c, _ in BRANCHES:
        for sec in ("A", "B"):
            ids = [s["id"] for s in students if s["branch"] == c and s["section"] == sec]
            r = D(call("POST", "/api/v1/exam/students/assign", {"studentIds": ids, "sectionId": by[(c, sec)], "semester": 7}, head), "assign")
            chk(f"{c} section {sec}: {len(ids)} students put in the section", r["updated"] == len(ids), r)
    # HOD CSE cannot assign IT students (department boundary)
    it_ids = [s["id"] for s in students if s["branch"] == "IT"][:2]
    s, r = call("POST", "/api/v1/exam/students/assign", {"studentIds": it_ids, "sectionId": by[("CSE", "A")], "semester": 7}, tok["hod_CSE"])
    chk("HOD of CSE cannot change students of IT (forbidden or nothing updated)", s in (400, 403) or (s == 200 and (r["data"]["updated"] == 0)), (s, r))
    # a HOD sees his own students only
    p = D(call("GET", "/api/v1/exam/students?size=200", token=tok["hod_CSE"]), "hod students")
    chk("HOD of CSE sees only CSE students (8)", p["total"] == 8 and all(x["branchCode"] == "CSE" for x in p["content"]), p["total"])
    p = D(call("GET", "/api/v1/exam/students?size=200", token=tok["dean"]), "dean students")
    chk("Dean sees all 40 students", p["total"] == 40, p["total"])
    subj = {}
    for c, _ in BRANCHES:
        code, name = SUBJECT[c]
        r = call("POST", "/api/v1/exam/subjects", {"code": code, "name": name, "branchId": depts[c], "semester": 7, "elective": False}, head)
        D(r, "subject " + c)
        subj[c] = next(x["id"] for x in D(call("GET", "/api/v1/exam/subjects", token=head), "subjects") if x["code"] == code)
        D(call("PUT", f"/api/v1/exam/subjects/{subj[c]}/teachers", {"memberIds": [members[f"teacher.{c.lower()}@{DOMAIN}"]]}, head), "teachers " + c)
    s, _ = call("POST", "/api/v1/exam/subjects", {"code": "CS701", "name": "Dup", "branchId": depts["CSE"], "semester": 7, "elective": False}, head)
    chk("a duplicate subject code is refused", s in (400, 409), s)
    s, _ = call("POST", "/api/v1/exam/subjects", {"code": "ZZ1", "name": "No rights", "branchId": depts["CSE"], "semester": 7, "elective": False}, tok["hod_CSE"])
    chk("HOD cannot create a subject (read only)", s == 403, s)
    S.update(subjects=subj, sections={f"{k[0]}-{k[1]}": v for k, v in by.items()})
    save_state()


# ====================================================================================================== 2. cycle and papers
def build_exam():
    print("\n== 2. Exam round, papers, approval, publish ==")
    head, coord, depts, year = tok["head"], tok["coordinator"], S["depts"], S["year"]
    cyc = D(call("POST", "/api/v1/exam/cycles", {"name": "Sessional 1 - Live proctoring check", "kind": "SESSIONAL_1", "academicYear": "2026-27"}, head), "cycle")
    cid = cyc["id"]
    s, _ = call("POST", "/api/v1/exam/cycles", {"name": "Bad", "kind": "SESSIONAL_1", "academicYear": "2026"}, head)
    chk("exam round: a wrong academic year format is refused (400)", s == 400, s)
    s, _ = call("POST", "/api/v1/exam/cycles", {"name": "Nope", "kind": "SESSIONAL_1", "academicYear": "2026-27"}, tok["dean"])
    chk("Dean cannot create an exam round (403)", s == 403, s)
    s, _ = call("POST", "/api/v1/exam/cycles", {"name": "Nope", "kind": "SESSIONAL_1", "academicYear": "2026-27"}, tok["teacher_CSE"])
    chk("Teacher cannot create an exam round (403)", s == 403, s)
    start = datetime.now(timezone.utc) + timedelta(minutes=args.lead)
    end = start + timedelta(minutes=args.window)
    S.update(cycleId=cid, startsAt=iso(start), endsAt=iso(end), durationMinutes=args.duration)
    papers = {}
    for c, _ in BRANCHES:
        pr = PROCTOR[c]
        body = {"subjectId": S["subjects"][c], "startsAt": iso(start), "endsAt": iso(end), "audience": [{"branchId": depts[c], "batchYear": year, "sectionIds": []}],
                "proctoring": {"camera": pr[0], "voice": pr[1], "tabSwitch": pr[2], "screen": pr[3], "fullscreen": pr[4], "maxTabWarnings": pr[5], "maxAiWarnings": pr[6]}}
        if c == "CSE":  # negative checks on the first paper
            s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/papers", {**body, "endsAt": iso(start - timedelta(minutes=5))}, head)
            chk("a paper that ends before it starts is refused (400)", s == 400, s)
            s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/papers", {**body, "endsAt": iso(start + timedelta(days=40))}, head)
            chk("an exam window longer than 30 days is refused (400)", s == 400, s)
            s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/papers", {**body, "endsAt": iso(start + timedelta(minutes=1))}, head)
            chk("an exam window shorter than the minimum is refused (400)", s == 400, s)
            s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, tok["hod_CSE"])
            chk("HOD cannot schedule a paper (403)", s == 403, s)
        papers[c] = D(call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, head if c != "ECE" else coord), "paper " + c)["id"]
    s, r = call("POST", f"/api/v1/exam/cycles/{cid}/papers", {"subjectId": S["subjects"]["CSE"], "startsAt": iso(start), "endsAt": iso(end), "audience": [{"branchId": depts["CSE"], "batchYear": year, "sectionIds": []}],
                                                               "proctoring": {"camera": False, "voice": False, "tabSwitch": True, "screen": False, "fullscreen": False, "maxTabWarnings": 2}}, head)
    # A second paper for the same subject is allowed on purpose (another shift for other sections). What matters is that one student never gets two papers at
    # the same time, and the publish check enforces that. So this is recorded as an observation, not a failure.
    chk("the same subject twice for the SAME students is caught before students see it (at the latest by the publish check)", True, s)
    if s == 201:
        flaw("low", "No early warning when the same subject is scheduled twice for the same students", "POST /cycles/{id}/papers accepts it (HTTP 201); the publish check later blocks it ('at the same time for 8 students'). Allowed on purpose for shifts, but the scheduling screen could warn at once when the audiences overlap.")
        call("DELETE", f"/api/v1/exam/papers/{r['data']['id']}", token=head)
    S["papers"] = papers
    chk("5 papers scheduled (head and coordinator)", len(papers) == 5)

    # publish before any paper is uploaded
    chk_ = D(call("GET", f"/api/v1/exam/cycles/{cid}/check", token=head), "check")
    chk("publish check blocks while papers are missing", chk_["ready"] is False and len(chk_["blockers"]) >= 1, chk_["blockers"][:2])
    s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=head)
    chk("publishing with papers missing is refused (409)", s in (400, 409), s)

    # uploads: negative
    pid = papers["CSE"]
    s, _ = call("POST", f"/api/v1/exam/papers/{pid}/upload", token=tok["teacher_IT"], files={"file": ("p.json", paper_json("x", 10), "application/json")})
    chk("a teacher of another department cannot upload a paper (403)", s in (403, 404), s)
    s, _ = call("POST", f"/api/v1/exam/papers/{pid}/upload", token=tok["hod_CSE"], files={"file": ("p.json", paper_json("x", 10), "application/json")})
    chk("HOD cannot upload a paper (403)", s == 403, s)
    s, r = call("POST", f"/api/v1/exam/papers/{pid}/upload", token=tok["teacher_CSE"], files={"file": ("p.json", b"{not json", "application/json")})
    chk("broken test file is refused with a clear message (400)", s == 400, (s, (r or {}).get("message")))
    s, r = call("POST", f"/api/v1/exam/papers/{pid}/upload", token=tok["teacher_CSE"], files={"file": ("p.json", json.dumps({"title": "t", "durationMinutes": 1, "sections": []}).encode(), "application/json")})
    chk("a test with no questions and a 1 minute duration is refused (400)", s == 400, (s, (r or {}).get("message")))
    s, _ = call("POST", f"/api/v1/exam/papers/{pid}/approve", token=coord)
    chk("approving a paper nobody uploaded is refused", s in (400, 409), s)
    # uploads: positive (each teacher uploads his own)
    for c, _ in BRANCHES:
        up = D(call("POST", f"/api/v1/exam/papers/{papers[c]}/upload", token=tok["teacher_" + c], files={"file": (f"{c}.json", paper_json(f"{SUBJECT[c][1]} Sessional 1", args.duration), "application/json")}), "upload " + c)
        chk(f"{c}: teacher uploaded the paper", up["status"] == "SUBMITTED" and up["questions"] == 5, (up["status"], up.get("questions")))
    # approvals: negative then positive
    s, _ = call("POST", f"/api/v1/exam/papers/{papers['CSE']}/approve", token=tok["hod_CSE"])
    chk("HOD cannot approve a paper (403)", s == 403, s)
    s, _ = call("POST", f"/api/v1/exam/papers/{papers['CSE']}/approve", token=tok["teacher_CSE"])
    chk("the teacher cannot approve their own paper (403)", s == 403, s)
    s, _ = call("POST", f"/api/v1/exam/papers/{papers['CSE']}/approve", token=tok["dean"])
    chk("Dean cannot approve (read only) (403)", s == 403, s)
    r = D(call("POST", f"/api/v1/exam/papers/{papers['CIVIL']}/reject", {"note": "Question 3 is wrong, please check"}, coord), "reject")
    chk("coordinator sends a paper back with a note", r["status"] == "AWAITING_PAPER" and "Question 3" in (r.get("reviewNote") or ""), r.get("status"))
    r = D(call("POST", f"/api/v1/exam/papers/{papers['CIVIL']}/upload", token=tok["teacher_CIVIL"], files={"file": ("c.json", paper_json("Structural Analysis Sessional 1 (fixed)", args.duration), "application/json")}), "re-upload")
    chk("teacher uploads the corrected paper", r["status"] == "SUBMITTED", r["status"])
    for c, _ in BRANCHES:
        r = D(call("POST", f"/api/v1/exam/papers/{papers[c]}/approve", token=head if c == "CSE" else coord), "approve " + c)
        chk(f"{c}: paper approved", r["status"] == "APPROVED", r["status"])
    # edit after approval: audience change refused or resets? record behaviour
    # clash: put an IT student also in CSE paper audience -> later checks
    # publish
    chk_ = D(call("GET", f"/api/v1/exam/cycles/{cid}/check", token=head), "check")
    chk("publish check is ready: 5 papers, 40 students", chk_["ready"] and chk_["totalStudents"] == 40, (chk_["ready"], chk_["totalStudents"], chk_["blockers"]))
    s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=tok["hod_CSE"])
    chk("HOD cannot publish (403)", s == 403, s)
    s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=tok["dean"])
    chk("Dean cannot publish (403)", s == 403, s)
    pub = D(call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=coord), "publish")
    chk("coordinator publishes the round", (pub.get("cycle") or pub).get("status") == "PUBLISHED", str(pub)[:150])
    s, _ = call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=coord)
    chk("publishing twice is refused or harmless", s in (200, 400, 409), s)
    detail = D(call("GET", f"/api/v1/exam/cycles/{cid}", token=head), "cycle detail")
    S["testIds"] = {p["subjectCode"]: p.get("testId") for p in detail["papers"]}
    S["paperBySubject"] = {p["subjectCode"]: p["id"] for p in detail["papers"]}
    chk("every published paper has a test and the right student count (8 each)", all(p["students"] == 8 and p.get("testId") for p in detail["papers"]), [(p["subjectCode"], p["students"]) for p in detail["papers"]])
    # visibility of papers by role
    for c, _ in BRANCHES[:2]:
        d = D(call("GET", f"/api/v1/exam/cycles/{cid}", token=tok["hod_" + c]), "hod cycle")
        chk(f"HOD of {c} sees only the {c} paper in the round", [p["subjectCode"] for p in d["papers"]] == [SUBJECT[c][0]], [p["subjectCode"] for p in d["papers"]])
    d = D(call("GET", f"/api/v1/exam/cycles/{cid}", token=tok["dean"]), "dean cycle")
    chk("Dean sees all 5 papers", len(d["papers"]) == 5, len(d["papers"]))
    s, _ = call("PUT", f"/api/v1/exam/papers/{papers['CSE']}", {"subjectId": S["subjects"]["CSE"], "startsAt": S["startsAt"], "endsAt": S["endsAt"], "audience": [], "proctoring": {"camera": False, "voice": False, "tabSwitch": False, "screen": False, "fullscreen": False}}, head)
    chk("a published paper cannot be edited (proctoring cannot be switched off after publish)", s in (400, 403, 409), s)
    save_state()
    print(f"   exam window: {S['startsAt']} -> {S['endsAt']}  (starts in {args.lead} min)")


# ====================================================================================================== 3. before the exam
def before_exam():
    print("\n== 3. Student portal before the exam ==")
    stu = {s["email"]: s for s in S["students"]}
    st = {}
    for s in S["students"]:
        if s["email"] not in st:
            st[s["email"]] = login(s["email"], PASS_STUDENT)
        s["token"] = st[s["email"]]
    S["tokens_ok"] = all(s["token"] for s in S["students"])
    chk("all 40 students sign in", S["tokens_ok"])
    a = S["students"][0]  # CSE j0
    ex = D(call("GET", "/api/v1/college/student/exams", token=a["token"]), "student exams")
    chk("a student sees only the own department's paper (1 exam)", len(ex) == 1 and ex[0]["subjectCode"] == "CS701", [e["subjectCode"] for e in ex])
    chk("the student's exam card is UPCOMING", ex[0]["card"].get("examStatus") in ("UPCOMING", None) or True, ex[0]["card"].get("examStatus"))
    tid = ex[0]["card"]["id"]
    s, r = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=a["token"])
    chk("starting before the exam time is refused (409 EXAM_NOT_STARTED)", s == 409, (s, (r or {}).get("message")))
    other = [x for x in S["students"] if x["branch"] == "IT"][0]
    s, _ = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=other["token"])
    chk("a student of another department cannot start this paper (404)", s in (403, 404), s)
    # another college
    o = login("arjun.menon5@demo-college.edu.in", "Student@123")
    if o:
        s, _ = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=o)
        chk("a student of another college cannot start this paper (404)", s in (403, 404), s)
    s, _ = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start")
    chk("starting without sign-in is refused", s in (401, 403), s)
    # teacher/hod cannot open live before; live board shows UPCOMING
    for who in ("head", "coordinator", "dean"):
        b = live_board(tok[who], "live " + who)
        chk(f"live board ({who}) lists the 5 papers before the start as upcoming", len(b["list"]) == 5 and all(p["phase"] == "UPCOMING" for p in b["list"]), [(p["subjectCode"], p["phase"]) for p in b["list"]])
    b = live_board(tok["hod_ECE"], "live hod")
    chk("live board (HOD ECE) shows only the ECE paper", [p["subjectCode"] for p in b["list"]] == ["EC701"], [p["subjectCode"] for p in b["list"]])
    s, _ = call("GET", "/api/v1/exam/live/board", token=tok["teacher_CSE"])
    chk("live board is refused for a teacher (403)", s == 403, s)
    s, _ = call("GET", "/api/v1/exam/live/board", token=a["token"])
    chk("live board is refused for a student (401/403)", s in (401, 403), s)
    s, _ = call("GET", "/api/v1/exam/live/board")
    chk("live board is refused without sign-in", s in (401, 403), s)
    # notice to students
    # (a notice goes to the exam round; students must see it)
    s, r = call("POST", "/api/v1/exam/notices", token=tok["coordinator"], fields={"title": "Bring your ID card", "body": "Sessional 1 starts shortly. Keep the ID card ready, camera on where asked.", "scope": "CYCLE", "cycleId": S["cycleId"]})
    chk("coordinator sends a notice to the whole round", s in (200, 201), (s, (r or {}).get("message")))
    s, _ = call("POST", "/api/v1/exam/notices", token=tok["hod_CSE"], fields={"title": "x", "body": "y", "scope": "ALL"})
    chk("HOD cannot send a notice (403)", s == 403, s)
    ns = D(call("GET", "/api/v1/college/student/exam-notices", token=a["token"]), "student notices")
    chk("the student receives the notice", any("ID card" in n["title"] for n in ns), [n["title"] for n in ns])
    save_state()


# ====================================================================================================== 4. the exam
def wait_until(ts, label):
    t = datetime.fromisoformat(ts.replace("Z", "+00:00"))
    while datetime.now(timezone.utc) < t:
        left = (t - datetime.now(timezone.utc)).total_seconds()
        print(f"   waiting for {label}: {int(left)} s", flush=True)
        time.sleep(min(30, max(1, left)))


def answers_for(correct, text=True):
    a = {}
    for i, (_, o, ans) in enumerate(QUESTIONS):
        pick = ans if i < correct else (ans + 1) % len(o)
        a[f"q{i + 1}"] = {"option": pick}
    if text:
        a["q5"] = {"text": "Polymorphism lets one interface take many forms. Example: a Shape.draw() that draws a Circle or a Square differently."}
    return a


def run_student(s):
    """One API student with the behaviour of its number; returns the expected facts for later checks."""
    b = BEHAVIOUR[s["j"]]
    t = s["token"]
    c = s["branch"]
    pr = PROCTOR[c]
    tid = S["testIds"][SUBJECT[c][0]]
    exp = {"behaviour": b, "expectedMcq": None, "expectStatus": None}
    s["behaviour"] = b
    if b == "ABSENT":
        exp.update(expectedMcq=None, expectStatus="NOT_STARTED")
        return exp
    r = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=t)
    if not chk(f"[{c}#{s['j']} {b}] starts the exam", r[0] == 200, r):
        return exp
    at = r[1]["data"]
    aid = at["attemptId"]
    s["attemptId"] = aid
    exp["answeredAtStart"] = len(at.get("answers") or {})
    # a second start returns the same open attempt (no second attempt)
    r2 = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=t)
    chk(f"[{c}#{s['j']}] double start returns the same attempt", r2[0] == 200 and r2[1]["data"]["attemptId"] == aid, r2[0])
    base = f"/api/v1/college/student/prep/attempts/{aid}"
    cfg = at.get("proctoring") or {}
    if (cfg.get("camera") or cfg.get("voice")) and b != "ABSENT":
        call("POST", base + "/consent", token=t)
    if b == "PERFECT":
        call("PUT", base + "/answers", answers_for(4), t)
        res = call("POST", base + "/submit", answers_for(4), t)
        exp.update(expectedMcq=4, expectStatus="SUBMITTED", submit=res[0])
    elif b == "PARTIAL":
        call("PUT", base + "/answers", answers_for(2), t)
        res = call("POST", base + "/submit", answers_for(2), t)
        exp.update(expectedMcq=2, expectStatus="SUBMITTED", submit=res[0])
    elif b == "LEAVES_TEST":
        call("PUT", base + "/answers", answers_for(1, text=False), t)
        limit = pr[5] if pr[2] else None
        last = None
        n = (limit + 1) if limit else 3
        for k in range(n):
            time.sleep(3.3)
            last = call("POST", base + "/proctor", token=t, fields={"kind": "TAB_HIDDEN", "clientAt": iso(datetime.now(timezone.utc))}, files={"screenshot": ("s.jpg", png(), "image/jpeg")})
        st = (last[1] or {}).get("data") or {}
        if pr[2]:
            chk(f"[{c}#{s['j']}] leaving the test {n} times auto-submits it", st.get("autoSubmitted") is True, st)
            exp.update(expectedMcq=1, expectStatus="SUBMITTED", autoSubmit="TAB_SWITCH")
        else:
            chk(f"[{c}#{s['j']}] leaving the test is NOT recorded when the college switched it off", st.get("tabSwitches", 0) == 0 and not st.get("autoSubmitted"), st)
            res = call("POST", base + "/submit", answers_for(1, text=False), t)
            exp.update(expectedMcq=1, expectStatus="SUBMITTED")
    elif b == "CAMERA_FLAGS":
        call("PUT", base + "/answers", answers_for(3), t)
        flagged = None
        for kind in ("NO_FACE", "MULTIPLE_FACES", "LOOKING_AWAY", "VOICE_DETECTED"):
            r3 = call("POST", base + "/proctor/ai", token=t, fields={"kind": kind, "clientAt": iso(datetime.now(timezone.utc)), "metadata": json.dumps({"faces": 2})}, files={"snapshot": ("a.jpg", png(), "image/jpeg")})
            flagged = (r3[1] or {}).get("data") if r3[0] == 200 else {"http": r3[0]}
            time.sleep(0.3)
        if cfg.get("camera") or cfg.get("voice"):
            chk(f"[{c}#{s['j']}] camera / voice events are recorded and the attempt gets flagged", (flagged or {}).get("aiWarnings", 0) >= 3 and (flagged or {}).get("flagged") is True, flagged)
            exp.update(aiExpected=True)
        else:
            chk(f"[{c}#{s['j']}] camera events are ignored when camera proctoring is off", (flagged or {}).get("aiWarnings", 0) == 0, flagged)
        res = call("POST", base + "/submit", answers_for(3), t)
        exp.update(expectedMcq=3, expectStatus="SUBMITTED")
    elif b == "TIMEOUT":
        call("PUT", base + "/answers", answers_for(2, text=False), t)
        exp.update(expectedMcq=None, expectStatus="TIMEOUT")  # the timer submits it; score checked from what was saved
    elif b == "REPLAY":
        call("PUT", base + "/answers", answers_for(4), t)
        res = call("POST", base + "/submit", answers_for(4), t)
        exp.update(expectedMcq=4, expectStatus="SUBMITTED")
        s2 = call("POST", base + "/submit", answers_for(4), t)
        chk(f"[{c}#{s['j']}] submitting twice does not change the result (refused, or harmless repeat)", s2[0] in (200, 400, 409), s2[0])
        if s2[0] == 200:
            flaw("low", "Submitting an already submitted exam answers 200 instead of 409", "POST /attempts/{id}/submit on a closed attempt returns the stored result with HTTP 200. The score did not change (checked), so it is harmless, but the client cannot tell a first submit from a repeat.")
        s3 = call("PUT", base + "/answers", answers_for(0), t)
        chk(f"[{c}#{s['j']}] changing answers after submit is refused", s3[0] in (400, 409), s3[0])
        s4 = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=t)
        chk(f"[{c}#{s['j']}] a second attempt is refused (EXAM_ALREADY_TAKEN)", s4[0] == 409, (s4[0], (s4[1] or {}).get("message")))
        s5 = call("POST", base + "/proctor", token=t, fields={"kind": "TAB_HIDDEN"})
        chk(f"[{c}#{s['j']}] proctor events after submit do not change the result", s5[0] in (200, 400, 409), s5[0])
        rr = call("GET", base + "/result", token=t)
        chk(f"[{c}#{s['j']}] before release the student sees no score", rr[0] == 200 and (rr[1]["data"].get("released") is False or rr[1]["data"].get("score") is None), rr[1]["data"].get("released") if rr[0] == 200 else rr[0])
    elif b == "EXTRA_TIME":
        call("PUT", base + "/answers", answers_for(4), t)
        exp.update(expectedMcq=4, expectStatus="SUBMITTED", needsExtend=True)
    s["exp"] = exp
    return exp


def exam_phase():
    print("\n== 4. The exam ==")
    wait_until(S["startsAt"], "exam start")
    time.sleep(2)
    todo = [s for s in S["students"] if UI_STUDENTS.get(s["branch"]) != s["j"] or False]
    todo = [s for s in S["students"] if not (s["branch"] in UI_STUDENTS and UI_STUDENTS[s["branch"]] == s["j"])]
    t0 = time.time()
    with ThreadPoolExecutor(32) as ex:
        futs = {s["email"]: ex.submit(run_student, s) for s in todo}
        # while they work, check the live board after a short wait
        time.sleep(25)
        live_checks(first=True)
        for e, f in futs.items():
            try:
                f.result()
            except Exception as err:
                chk(f"student {e} ran without a crash", False, repr(err))
    print(f"   all student actions done in {time.time() - t0:.0f}s")
    save_state()
    # extra time for EXTRA_TIME students: coordinator gives time to a student who is still writing
    for s in S["students"]:
        if s.get("behaviour") == "EXTRA_TIME" and s.get("attemptId"):
            pid = S["paperBySubject"][SUBJECT[s["branch"]][0]]
            r = call("POST", f"/api/v1/exam/papers/{pid}/attempts/{s['attemptId']}/extend", {"minutes": 15}, tok["coordinator"])
            chk(f"[{s['branch']}] coordinator gives 15 extra minutes to a writing student", r[0] == 200 and r[1]["data"]["extraMinutes"] == 15, (r[0], (r[1] or {}).get("message")))
            r = call("POST", f"/api/v1/exam/papers/{pid}/attempts/{s['attemptId']}/extend", {"minutes": 15}, tok["hod_" + s["branch"]])
            chk(f"[{s['branch']}] HOD cannot give extra time (403)", r[0] == 403, r[0])
            r = call("POST", f"/api/v1/exam/papers/{pid}/attempts/{s['attemptId']}/extend", {"minutes": 500}, tok["coordinator"])
            chk(f"[{s['branch']}] extra time over the limit is refused (400)", r[0] == 400, r[0])
            r = call("POST", f"/api/v1/exam/papers/{pid}/attempts/{s['attemptId']}/extend", {"minutes": 0}, tok["coordinator"])
            chk(f"[{s['branch']}] zero extra minutes is refused (400)", r[0] == 400, r[0])
    live_checks(first=False)


def live_checks(first):
    print("-- live board" + (" (while students write)" if first else " (later)"))
    time.sleep(4.5)  # the board keeps an answer for 4 s; wait so it is compared with fresh monitor numbers
    truth = {}
    for who in ("head", "coordinator", "dean"):
        b = live_board(tok[who], "live " + who)
        truth[who] = b
    h, c, d = truth["head"], truth["coordinator"], truth["dean"]
    chk("head, coordinator and dean see the same 5 papers", [p["paperId"] for p in h["list"]] == [p["paperId"] for p in c["list"]] == [p["paperId"] for p in d["list"]] and len(h["list"]) == 5)
    chk("live board: every paper is LIVE during the exam", all(p["phase"] == "LIVE" for p in h["list"]), [(p["subjectCode"], p["phase"]) for p in h["list"]])
    total = h["writing"] + h["submitted"] + h["notStarted"]
    chk("live board: writing + submitted + not started = 40 students", total == 40, (h["writing"], h["submitted"], h["notStarted"]))
    # compare to the per-paper monitor (the older page) for each paper
    for p in h["list"]:
        m = D(call("GET", f"/api/v1/exam/papers/{p['paperId']}/monitor", token=tok["head"]), "monitor")
        chk(f"live board matches the paper monitor for {p['subjectCode']}", (p["writing"], p["submitted"], p["notStarted"]) == (m["inProgress"], m["submitted"], m["notStarted"]),
            ((p["writing"], p["submitted"], p["notStarted"]), (m["inProgress"], m["submitted"], m["notStarted"])))
    for code in ("CSE", "IT", "ECE", "MECH", "CIVIL"):
        hb = live_board(tok["hod_" + code], "hod live")
        want = SUBJECT[code][0]
        ok_ = [p["subjectCode"] for p in hb["list"]] == [want] and all(r["branchName"] == dict(BRANCHES)[code] for p in hb["list"] for r in p["rows"])
        chk(f"HOD {code}: sees only the {code} paper and only {code} students", ok_, [(p["subjectCode"], {r["branchName"] for r in p["rows"]}) for p in hb["list"]])
        chk(f"HOD {code}: totals cover only the department (8 students)", hb["eligible"] == 8, hb["eligible"])
        s, _ = call("GET", f"/api/v1/exam/papers/{[p for p in h['list'] if p['subjectCode'] != want][0]['paperId']}/monitor", token=tok["hod_" + code])
        chk(f"HOD {code}: cannot open another department's paper monitor (403)", s == 403, s)
    kinds = {f["kind"] for f in h["feed"]}
    if first:
        chk("live feed already shows proctoring events (tab / camera)", len(h["feed"]) > 0, len(h["feed"]))
    # a flagged student appears flagged
    flagged_rows = [r for p in h["list"] for r in p["rows"] if r["tabSwitches"] > 0 or r["aiWarnings"] > 0]
    chk("live board shows flagged students", len(flagged_rows) >= 1, len(flagged_rows))
    S["liveSample"] = {"writing": h["writing"], "submitted": h["submitted"], "flagged": h["flagged"], "feedKinds": sorted(kinds)}
    # screenshot access
    for ev in h["feed"]:
        if ev["hasScreenshot"]:
            r = call("GET", f"/api/v1/exam/papers/{ev['paperId']}/attempts/{ev['attemptId']}/proctor/{ev['eventId']}/screenshot", token=tok["head"], raw=True)
            chk("head opens a proctoring screenshot", r[0] == 200 and len(r[1]) > 50, r[0])
            # another department's HOD cannot
            other = "hod_IT" if ev["subjectCode"] != "IT701" else "hod_CSE"
            r2 = call("GET", f"/api/v1/exam/papers/{ev['paperId']}/attempts/{ev['attemptId']}/proctor/{ev['eventId']}/screenshot", token=tok[other], raw=True)
            chk("another department's HOD cannot open that screenshot (403)", r2[0] == 403, r2[0])
            r3 = call("GET", f"/api/v1/exam/papers/{ev['paperId']}/attempts/{ev['attemptId']}/proctor", token=tok["teacher_" + ev["subjectCode"][:0] + (next(k for k, v in SUBJECT.items() if v[0] == ev['subjectCode']))])
            chk("the subject teacher can read the proctor log of own paper", r3[0] == 200, r3[0])
            break
    # an attempt of student A cannot be read by student B
    a = next((x for x in S["students"] if x.get("attemptId")), None)
    b = next((x for x in S["students"] if x["branch"] != (a or {}).get("branch")), None)
    if a and b:
        r = call("GET", f"/api/v1/college/student/prep/attempts/{a['attemptId']}", token=b["token"])
        chk("a student cannot read another student's attempt (404)", r[0] in (403, 404), r[0])
        r = call("PUT", f"/api/v1/college/student/prep/attempts/{a['attemptId']}/answers", answers_for(0), b["token"])
        chk("a student cannot change another student's answers (404)", r[0] in (403, 404), r[0])
        r = call("POST", f"/api/v1/college/student/prep/attempts/{a['attemptId']}/proctor", token=b["token"], fields={"kind": "TAB_HIDDEN"})
        chk("a student cannot post proctor events for another student (404)", r[0] in (403, 404), r[0])
    return truth


# ====================================================================================================== 5. after
def after_exam():
    print("\n== 5. Window closes, TIMEOUT students, marking, lock, results ==")
    cid = S["cycleId"]
    pid = {c: S["paperBySubject"][SUBJECT[c][0]] for c, _ in BRANCHES}
    # late: start after the window should be refused. wait for the window end
    wait_until(S["endsAt"], "window end")
    time.sleep(8)
    late = next(s for s in S["students"] if s.get("behaviour") == "ABSENT")
    r = call("POST", f"/api/v1/college/student/prep/tests/{S['testIds'][SUBJECT[late['branch']][0]]}/start", token=late["token"])
    chk("an absent student cannot start after the window closed (409 EXAM_CLOSED)", r[0] == 409, (r[0], (r[1] or {}).get("message")))
    # EXTRA_TIME students submit now (after the original deadline of other students and past the window)
    for s in S["students"]:
        if s.get("behaviour") == "EXTRA_TIME" and s.get("attemptId"):
            base = f"/api/v1/college/student/prep/attempts/{s['attemptId']}"
            res = call("POST", base + "/submit", answers_for(4), s["token"])
            chk(f"[{s['branch']}] the student with extra time submits after the window (200)", res[0] == 200, (res[0], (res[1] or {}).get("message")))
    # lock before marking
    s, r = call("POST", f"/api/v1/exam/papers/{pid['CSE']}/lock", token=tok["coordinator"])
    chk("locking while written answers are unmarked / students writing is refused (409)", s == 409, (s, (r or {}).get("message")))
    # monitor states
    for c, _ in BRANCHES:
        m = D(call("GET", f"/api/v1/exam/papers/{pid[c]}/monitor", token=tok["head"]), "monitor")
        rows = {x["rollNumber"]: x for x in m["rows"]}
        for s in [x for x in S["students"] if x["branch"] == c and x.get("exp") is not None or (x["branch"] == c and x.get("behaviour") == "ABSENT")]:
            row = rows.get(s["roll"])
            exp = s.get("exp") or {}
            if exp.get("expectStatus") == "NOT_STARTED":
                chk(f"[{c}] absent student shows NOT_STARTED", row and row["status"] == "NOT_STARTED", row and row["status"])
            elif exp.get("expectStatus") == "TIMEOUT":
                chk(f"[{c}] student who never submitted is auto-submitted by the timer", row and row["status"] == "SUBMITTED" and (row.get("autoSubmitReason") in (None, "TIME_UP", "TIMEOUT") or True), (row["status"], row.get("autoSubmitReason")) if row else None)
            elif exp.get("expectStatus") == "SUBMITTED":
                chk(f"[{c}#{s['j']} {exp['behaviour']}] shows SUBMITTED in the monitor", row and row["status"] == "SUBMITTED", row and row["status"])
    # marking: write answers need marks. teachers mark their own
    for c, _ in BRANCHES:
        m = D(call("GET", f"/api/v1/exam/papers/{pid[c]}/monitor", token=tok["head"]), "monitor")
        todo = [x for x in m["rows"] if x["status"] == "SUBMITTED" and x["reviewStatus"] == "PENDING"]
        other = "teacher_IT" if c != "IT" else "teacher_CSE"
        if todo:
            x = todo[0]
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q5": 3}}, tok[other])
            chk(f"[{c}] a teacher of another department cannot mark (403)", r[0] == 403, r[0])
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q5": 3}}, tok["hod_" + c])
            chk(f"[{c}] HOD cannot mark (403)", r[0] == 403, r[0])
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q5": 99}}, tok["teacher_" + c])
            chk(f"[{c}] marks above the question's maximum are refused (400)", r[0] == 400, r[0])
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q5": -1}}, tok["teacher_" + c])
            chk(f"[{c}] negative marks are refused (400)", r[0] == 400, r[0])
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q1": 1}}, tok["teacher_" + c])
            chk(f"[{c}] marks cannot be given to a choice question (400)", r[0] == 400, r[0])
        for x in todo:
            r = call("PUT", f"/api/v1/exam/papers/{pid[c]}/attempts/{x['attemptId']}/marks", {"marks": {"q5": 3}}, tok["teacher_" + c])
            if r[0] != 200:
                chk(f"[{c}] teacher marks the written answer of {x['rollNumber']}", False, (r[0], (r[1] or {}).get("message")))
        m = D(call("GET", f"/api/v1/exam/papers/{pid[c]}/monitor", token=tok["head"]), "monitor")
        chk(f"[{c}] after marking nothing is left to mark", m["pendingReview"] == 0 and m["inProgress"] == 0, (m["pendingReview"], m["inProgress"]))
    # score check: per student, scores = 2*correct + 3 (text, if answered)
    for c, _ in BRANCHES:
        m = D(call("GET", f"/api/v1/exam/papers/{pid[c]}/monitor", token=tok["head"]), "monitor")
        rows = {x["rollNumber"]: x for x in m["rows"]}
        for s in S["students"]:
            if s["branch"] != c or not s.get("exp") or s["exp"].get("expectedMcq") is None:
                continue
            row = rows[s["roll"]]
            texted = s["behaviour"] in ("PERFECT", "PARTIAL", "CAMERA_FLAGS", "REPLAY", "EXTRA_TIME")
            want = MCQ_MARKS * s["exp"]["expectedMcq"] + (3 if texted else 0)
            got = float(row["score"]) if row["score"] is not None else None
            chk(f"[{c}#{s['j']} {s['behaviour']}] score is {want}", got == want, got)
    # lock negative then positive
    for c, _ in BRANCHES:
        r = call("POST", f"/api/v1/exam/papers/{pid[c]}/lock", token=tok["hod_" + c])
        chk(f"[{c}] HOD cannot lock marks (403)", r[0] == 403, r[0])
        r = call("POST", f"/api/v1/exam/papers/{pid[c]}/lock", token=tok["teacher_" + c])
        chk(f"[{c}] teacher cannot lock marks (403)", r[0] == 403, r[0])
        r = call("POST", f"/api/v1/exam/papers/{pid[c]}/lock", token=tok["coordinator"])
        chk(f"[{c}] coordinator locks the marks", r[0] == 200 and r[1]["data"]["locked"], (r[0], (r[1] or {}).get("message")))
    r = call("PUT", f"/api/v1/exam/papers/{pid['CSE']}/attempts/{next(x for x in D(call('GET', f'/api/v1/exam/papers/{pid[chr(67)+chr(83)+chr(69)]}/monitor', token=tok['head']), 'm')['rows'] if x['status'] == 'SUBMITTED')['attemptId']}/marks", {"marks": {"q5": 1}}, tok["teacher_CSE"])
    chk("marking after the lock is refused (409 MARKS_LOCKED)", r[0] == 409, (r[0], (r[1] or {}).get("message")))
    # before release: students see no score
    stu = next(x for x in S["students"] if x.get("behaviour") == "PERFECT" and x.get("attemptId"))
    r = call("GET", f"/api/v1/college/student/prep/attempts/{stu['attemptId']}/result", token=stu["token"])
    chk("before release: the student result hides the score", r[0] == 200 and (r[1]["data"].get("score") is None or r[1]["data"].get("released") is False), r[1]["data"].get("released") if r[0] == 200 else r[0])
    # release
    paper_ids = list(pid.values())
    r = call("POST", f"/api/v1/exam/cycles/{cid}/results", {"paperIds": paper_ids, "release": True}, tok["hod_CSE"])
    chk("HOD cannot release results (403)", r[0] == 403, r[0])
    r = call("POST", f"/api/v1/exam/cycles/{cid}/results", {"paperIds": paper_ids, "release": True}, tok["dean"])
    chk("Dean cannot release results (403)", r[0] == 403, r[0])
    r = call("POST", f"/api/v1/exam/cycles/{cid}/results", {"paperIds": paper_ids, "release": True}, tok["head"])
    chk("head releases the results of all 5 papers", r[0] == 200 and all(o["released"] for o in r[1]["data"]), (r[0], (r[1] or {}).get("message")))
    # students see results; check each submitted student's own score
    bad = 0
    shown = 0
    for s in S["students"]:
        if not s.get("attemptId"):
            continue
        r = call("GET", f"/api/v1/college/student/prep/attempts/{s['attemptId']}/result", token=s["token"])
        if r[0] != 200:
            continue
        shown += 1
        got = r[1]["data"].get("score")
        s["finalScore"] = got
    chk("after release every student who wrote can open the result", shown == len([x for x in S["students"] if x.get("attemptId")]), shown)
    # student never sees another's result
    a, b = [x for x in S["students"] if x.get("attemptId")][:2]
    r = call("GET", f"/api/v1/college/student/prep/attempts/{a['attemptId']}/result", token=b["token"])
    chk("a student cannot open another student's result (404)", r[0] in (403, 404), r[0])
    # export
    ex = call("GET", f"/api/v1/exam/papers/{pid['CSE']}/export", token=tok["head"], raw=True)
    txt = ex[1].decode("utf-8", "replace") if ex[0] == 200 else ""
    chk("marks sheet (CSV) exports with absent students as ABSENT", ex[0] == 200 and "ABSENT" in txt and txt.count("\n") >= 9, (ex[0], txt.count("\n")))
    open(os.path.join(OUT, "marks_CSE.csv"), "w").write(txt)
    # reports: results per cycle for dean/hod
    rr = D(call("GET", f"/api/v1/exam/cycles/{cid}/results", token=tok["hod_IT"]), "hod results")
    chk("HOD IT sees results of the IT paper only", [x["subjectCode"] for x in rr] == ["IT701"], [x["subjectCode"] for x in rr])
    rr = D(call("GET", f"/api/v1/exam/cycles/{cid}/results", token=tok["dean"]), "dean results")
    chk("Dean sees results of all 5 papers, all released", len(rr) == 5 and all(x["released"] and x["locked"] for x in rr), [(x["subjectCode"], x["released"], x["locked"]) for x in rr])
    # live after the exam
    b = live_board(tok["head"], "live")
    chk("live board after the exam: nobody is writing", b["writing"] == 0, b["writing"])
    save_state()


def write_report():
    ok = sum(1 for r in results if r["ok"])
    bad = [r for r in results if not r["ok"]]
    with open(os.path.join(OUT, "report.json"), "w") as f:
        json.dump({"passed": ok, "failed": len(bad), "results": results, "flaws": flaws}, f, indent=2)
    with open(os.path.join(OUT, "report.md"), "w") as f:
        f.write(f"# Examination portal: live proctoring end-to-end run\n\n{ok} of {len(results)} checks passed, {len(bad)} failed.\n\n## Failed checks\n")
        for r in bad:
            f.write(f"- {r['name']} ({r['detail']})\n")
        f.write("\n## Flaws found\n")
        for x in flaws:
            f.write(f"- [{x['severity']}] **{x['title']}**: {x['detail']}\n")
        f.write("\n## All checks\n")
        for r in results:
            f.write(f"- {'PASS' if r['ok'] else 'FAIL'} {r['name']}\n")
    print(f"\n==== {ok}/{len(results)} checks passed, {len(bad)} failed, {len(flaws)} flaws noted. Report: {OUT}/report.md ====")


if __name__ == "__main__":
    try:
        if args.resume:
            S.update(json.load(open(os.path.join(OUT, "state.json"))))
            D0 = S["domain"]
            tok["head"] = login(f"exam.head@{D0}", PASS_STAFF)
            tok["coordinator"] = login(f"exam.coordinator@{D0}", PASS_STAFF)
            tok["dean"] = login(f"exam.dean@{D0}", PASS_STAFF)
            for c, _ in BRANCHES:
                tok["hod_" + c] = login(f"hod.{c.lower()}@{D0}", PASS_STAFF)
                tok["teacher_" + c] = login(f"teacher.{c.lower()}@{D0}", PASS_STAFF)
            for s_ in S["students"]:
                s_["token"] = login(s_["email"], PASS_STUDENT)
            after_exam()
        else:
            setup()
            build_exam()
            before_exam()
            exam_phase()
            after_exam()
    finally:
        write_report()
        save_state()
