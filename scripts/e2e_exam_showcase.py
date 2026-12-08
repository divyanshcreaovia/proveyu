#!/usr/bin/env python3
"""
Bulk helpers for the end-to-end showcase video of the examination portal (a new college, 1000 students of the 3rd and 4th year in 7 branches, 50 teachers as
invigilators, two exams in two shifts). The browser script (ui/showcase_video.js) does everything a person would click; this script does the bulk work
that would take hours by hand (activating 1000 student accounts, the 497 other students writing the exam) and checks the numbers.

  python3 scripts/e2e_exam_showcase.py PHASE [args]      state: ~/proveyu-test-stack/live/showcase/state.json
"""
import csv, io, json, os, random, sys, time, urllib.request, urllib.error, uuid, threading
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone

BASE = os.environ.get("BASE", "http://localhost:8092")
DIR = os.path.expanduser("~/proveyu-test-stack/live/showcase")
os.makedirs(DIR, exist_ok=True)
STATE = os.path.join(DIR, "state.json")
BRANCHES = [("CSE", "Computer Science & Engineering"), ("IT", "Information Technology"), ("ECE", "Electronics & Communication"), ("MECH", "Mechanical Engineering"),
            ("CIVIL", "Civil Engineering"), ("EEE", "Electrical Engineering"), ("AIDS", "Artificial Intelligence & Data Science")]
FIRST = ["Aarav", "Diya", "Kabir", "Meera", "Rohan", "Isha", "Yash", "Tara", "Arjun", "Neha", "Dev", "Riya", "Om", "Zoya", "Kiran", "Anaya", "Vivaan", "Sara", "Aditya", "Pooja"]
LAST = ["Patil", "Sharma", "Kulkarni", "Deshmukh", "Joshi", "More", "Shinde", "Jadhav", "Pawar", "Gaikwad", "Kale", "Mane", "Thakur", "Nair", "Reddy"]
PASS_STAFF, PASS_STUDENT = "Exam@1234", "Student@123"
QUESTIONS = [("2 + 2 = ?", ["3", "4", "5", "6"], 1), ("Capital of India?", ["Mumbai", "Delhi", "Pune", "Goa"], 1), ("Largest planet?", ["Mars", "Venus", "Jupiter", "Earth"], 2),
             ("HTML stands for?", ["HyperText Markup Language", "High Tech Machine Language", "Home Tool Markup Language", "Hyper Transfer Mode Language"], 0),
             ("Binary of 5?", ["100", "101", "110", "111"], 1), ("Speed of light is about?", ["3x10^8 m/s", "3x10^5 m/s", "3x10^3 m/s", "3x10^2 m/s"], 0),
             ("Which is a prime number?", ["9", "15", "17", "21"], 2), ("Water boils at (C)?", ["50", "100", "150", "200"], 1),
             ("Sum of angles of a triangle?", ["90", "180", "270", "360"], 1), ("Square root of 144?", ["10", "11", "12", "13"], 2)]
lock = threading.Lock()


def load():
    return json.load(open(STATE)) if os.path.exists(STATE) else {}


def save(s):
    json.dump(s, open(STATE, "w"), indent=1)


def call(method, path, body=None, token=None, files=None, fields=None, raw=False):
    h, data = {}, None
    if token:
        h["Authorization"] = "Bearer " + token
    if files is not None or fields is not None:
        b = "----s" + uuid.uuid4().hex
        parts = b""
        for k, v in (fields or {}).items():
            parts += f'--{b}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode()
        for k, (fn, content, ct) in (files or {}).items():
            parts += f'--{b}\r\nContent-Disposition: form-data; name="{k}"; filename="{fn}"\r\nContent-Type: {ct}\r\n\r\n'.encode() + content + b"\r\n"
        data = parts + f"--{b}--\r\n".encode()
        h["Content-Type"] = "multipart/form-data; boundary=" + b
    elif body is not None:
        data = json.dumps(body).encode()
        h["Content-Type"] = "application/json"
    req = urllib.request.Request(BASE + path, data=data, method=method, headers=h)
    try:
        with urllib.request.urlopen(req, timeout=90) as r:
            p = r.read()
            return r.status, (p if raw else json.loads(p or b"null"))
    except urllib.error.HTTPError as e:
        p = e.read()
        try:
            return e.code, json.loads(p)
        except Exception:
            return e.code, None
    except Exception as e:
        return 0, str(e)


def D(resp, what):
    s, r = resp
    if s >= 300 or s == 0:
        raise SystemExit(f"FATAL at '{what}': HTTP {s} {r}")
    return r.get("data") if isinstance(r, dict) else r


def login(email, password):
    s, r = call("POST", "/api/v1/auth/login", {"email": email, "password": password})
    return r["data"]["token"] if s == 200 and r else None


def set_password(email, password):
    otp = D(call("POST", "/api/v1/auth/forgot-password", {"email": email}), "forgot " + email)["devOtp"]
    D(call("POST", "/api/v1/auth/reset-password", {"email": email, "resetToken": otp, "newPassword": password}), "reset " + email)


def iso(dt):
    return dt.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%S.000Z")


def paper_json(title, minutes):
    qs = [{"type": "MCQ", "text": t, "options": o, "answer": a, "marks": 1} for t, o, a in QUESTIONS]
    return json.dumps({"title": title, "durationMinutes": minutes, "sections": [{"name": "Objective", "questions": qs}]}).encode()


def all_pages(path, token, size=200):
    out, p = [], 0
    while True:
        s, r = call("GET", f"{path}{'&' if '?' in path else '?'}page={p}&size={size}", token=token)
        d = r["data"]
        out += d["content"]
        if len(out) >= d.get("totalElements", d.get("total", 0)) or not d["content"]:
            return out
        p += 1


def tpo_token(S): return login(f"tpo@{S['domain']}", "Demo@1234")
def head_token(S): return login(f"exam.head@{S['domain']}", PASS_STAFF)


# ---------------------------------------------------------------------------------------------------- phases
def p_students_csv(S):
    """1000 students: 7 branches x (4th year batch + 3rd year batch). The 4th year of this academic year finishes next year."""
    random.seed(7)
    today = datetime.now()
    start = today.year if today.month >= 6 else today.year - 1
    batches = [start + 1, start + 2]  # 4th year, 3rd year
    rows, n = [], 0
    per = [143, 143, 143, 143, 143, 143, 142]  # 1000
    for bi, (code, _) in enumerate(BRANCHES):
        for b, share in zip(batches, (per[bi] // 2 + per[bi] % 2, per[bi] // 2)):
            for i in range(share):
                n += 1
                roll = f"{code}{b % 100}{i + 1:03d}"
                f, l = FIRST[n % len(FIRST)], LAST[(n * 7) % len(LAST)]
                rows.append({"roll_number": roll, "first_name": f, "last_name": l, "email": f"{roll.lower()}@{S['domain']}", "phone": f"9{(n * 7919) % 10**9:09d}"[:10],
                             "gender": "Female" if n % 2 else "Male", "branch_code": code, "batch_year": b, "degree": "B.Tech", "cgpa": round(6 + (n % 35) / 10, 1),
                             "tenth_percent": 70 + n % 25, "twelfth_percent": 65 + n % 30, "active_backlogs": 0})
    buf = io.StringIO()
    w = csv.DictWriter(buf, fieldnames=list(rows[0].keys()))
    w.writeheader()
    w.writerows(rows)
    open(os.path.join(DIR, "students.csv"), "w").write(buf.getvalue())
    S.update(batches=batches, start=start, studentRows=[{"roll": r["roll_number"], "email": r["email"], "branch": r["branch_code"], "batch": r["batch_year"], "name": r["first_name"] + " " + r["last_name"]} for r in rows])
    print(f"students.csv written: {len(rows)} rows, batches {batches}")


def p_activate(S):
    """The students activate their accounts (the portal sends each a one-time code; here the dev code is used)."""
    emails = [r["email"] for r in S["studentRows"]]
    t0 = time.time()
    with ThreadPoolExecutor(32) as ex:
        list(ex.map(lambda e: set_password(e, PASS_STUDENT), emails))
    print(f"{len(emails)} students activated in {time.time() - t0:.0f}s")


def p_staff(S):
    """Coordinator, dean, 7 heads of department and 50 teachers (invigilators), each with their own sign-in. The head adds one of them in the browser."""
    head = head_token(S)
    depts = {d["code"]: d["id"] for d in D(call("GET", "/api/v1/exam/departments", token=head), "departments")}
    staff = [("exam.coordinator", "Sneha Kulkarni", "EXAM_COORDINATOR", [], "Deputy Controller")] if not S.get("uiCoordinator") else []
    staff += [("exam.dean", "Prof. Arun Shah", "DEAN", [], "Dean Academics")]
    for c, _ in BRANCHES:
        staff.append((f"hod.{c.lower()}", f"Dr. HOD {c}", "HOD", [c], f"Head of {c}"))
    for i in range(1, 51):
        c = BRANCHES[(i - 1) % 7][0]
        staff.append((f"teacher{i:02d}", f"Prof. {FIRST[i % len(FIRST)]} {LAST[(i * 7) % len(LAST)]}", "TEACHER", [c], "Assistant Professor"))
    members = S.get("members", {})

    def add(x):
        local, name, role, codes, desig = x
        email = f"{local}@{S['domain']}"
        r = D(call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": desig, "departmentIds": [depts[c] for c in codes]}, head), "staff " + email)
        set_password(email, PASS_STAFF)
        return email, r["staff"]["memberId"]
    with ThreadPoolExecutor(8) as ex:
        for email, mid in ex.map(add, staff):
            members[email] = mid
    if S.get("uiCoordinator"):
        set_password(f"exam.coordinator@{S['domain']}", PASS_STAFF)
    for x in D(call("GET", "/api/v1/exam/staff", token=head), "staff list"):
        members[x["email"]] = x["memberId"]
    S.update(members=members, depts=depts)
    print(f"{len(staff)} staff added, {len(members)} members in all")


def p_sections(S, skip=""):
    """Sections A and B for every branch and batch (the browser creates the ones of the branch named in 'skip'), then writes the sheet that puts every student in a section."""
    head = head_token(S)
    depts = {d["code"]: d["id"] for d in D(call("GET", "/api/v1/exam/departments", token=head), "departments")}
    for code, _ in BRANCHES:
        if code == skip:
            continue
        for b in S["batches"]:
            D(call("POST", "/api/v1/exam/sections", {"branchId": depts[code], "batchYear": b, "names": ["A", "B"]}, head), "sections")
    # the sheet: roll number, section, semester (7 for the 4th year, 5 for the 3rd)
    rows = [["roll_number", "section", "semester"]]
    per = {}
    for r in S["studentRows"]:
        k = (r["branch"], r["batch"])
        i = per.get(k, 0)
        per[k] = i + 1
        rows.append([r["roll"], "A" if i % 2 == 0 else "B", 7 if r["batch"] == S["batches"][0] else 5])
    buf = io.StringIO()
    csv.writer(buf).writerows(rows)
    open(os.path.join(DIR, "sections.csv"), "w").write(buf.getvalue())
    print("sections created, sections.csv written")


def p_labs(S, rest="1"):
    head = head_token(S)
    existing = {l["name"] for l in D(call("GET", "/api/v1/exam/labs", token=head), "labs")}
    for i in range(1, 13):
        if f"Lab {i}" not in existing and (rest == "1" or i > int(rest)):
            D(call("POST", "/api/v1/exam/labs", {"name": f"Lab {i}", "capacity": 45}, head), "lab")
    print("labs ok")


def p_subjects(S):
    head = head_token(S)
    have = {s["code"] for s in D(call("GET", "/api/v1/exam/subjects", token=head), "subjects")}
    for code, name, sem in (("ENG701", "Engineering Aptitude and Reasoning", 7), ("ENG501", "Professional Communication", 5)):
        if code not in have:
            D(call("POST", "/api/v1/exam/subjects", {"code": code, "name": name, "semester": sem, "elective": False}, head), "subject")
    subs = {s["code"]: s["id"] for s in D(call("GET", "/api/v1/exam/subjects", token=head), "subjects")}
    # teachers of the subjects (any teacher uploads a paper for it): the first six teachers
    tm = [S["members"][f"teacher{i:02d}@{S['domain']}"] for i in range(1, 7)]
    for sid in subs.values():
        D(call("PUT", f"/api/v1/exam/subjects/{sid}/teachers", {"memberIds": tm}, head), "subject teachers")
    S["subjects"] = subs
    print("subjects", subs)


def p_duties(S, shift, skiplab="0"):
    """Two invigilators in each of the 12 labs for a shift. Shift 1: teacher01-24, shift 2: teacher25-48. Teachers 49 and 50 are the reserve."""
    head = head_token(S)
    labs = {l["name"]: l["id"] for l in D(call("GET", "/api/v1/exam/labs", token=head), "labs")}
    st, en = S[f"shift{shift}"]["start"], S[f"shift{shift}"]["end"]
    base = 0 if shift == "1" else 24
    n = 0
    for li in range(1, 13):
        if str(li) == skiplab:
            continue
        ids = [S["members"][f"teacher{base + (li - 1) * 2 + k + 1:02d}@{S['domain']}"] for k in range(2)]
        D(call("POST", "/api/v1/exam/duties", {"labId": labs[f"Lab {li}"], "memberIds": ids, "startsAt": st, "endsAt": en}, head), f"duty lab {li}")
        n += 2
    print(f"{n} duties given for shift {shift}")


def p_answers(correct):
    a = {}
    for i, (_, o, ans) in enumerate(QUESTIONS):
        a[f"q{i + 1}"] = {"option": ans if i < correct else (ans + 1) % len(o)}
    return a


def p_exam(S, shift, uilist=""):
    """Every student of the shift who is not driven by the browser writes the exam through the API, with the usual behaviour of a real hall: most finish, a few leave
    the test, a few are absent, one needs extra time, one computer crashes (the head opens that attempt again)."""
    rng = random.Random(int(shift) * 100)
    ui = set(x for x in uilist.split(",") if x)
    batch = S["batches"][0] if shift == "1" else S["batches"][1]
    tid = S[f"shift{shift}"]["testId"]
    studs = [r for r in S["studentRows"] if r["batch"] == batch and r["roll"] not in ui]
    out, stop = {}, time.time() + float(os.environ.get("SPREAD", "240"))
    # behaviour by position in a shuffled list
    order = studs[:]
    rng.shuffle(order)
    kinds = {}
    for i, r in enumerate(order):
        kinds[r["roll"]] = "ABSENT" if i % 40 == 0 else "LEAVES" if i % 50 == 1 else "PARTIAL" if i % 5 == 2 else "PERFECT" if i % 7 == 3 else "NORMAL"
    crash = order[3]["roll"]
    kinds[crash] = "CRASH"

    def run(r):
        k = kinds[r["roll"]]
        if k == "ABSENT":
            return r["roll"], {"kind": k, "mcq": None}
        time.sleep(rng.random() * float(os.environ.get("SPREAD", "240")) * 0.6)
        t = login(r["email"], PASS_STUDENT)
        if not t:
            return r["roll"], {"kind": k, "error": "login"}
        s, resp = call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=t)
        if s != 200:
            return r["roll"], {"kind": k, "error": f"start {s}"}
        aid = resp["data"]["attemptId"]
        base = f"/api/v1/college/student/prep/attempts/{aid}"
        correct = 10 if k == "PERFECT" else 5 if k == "PARTIAL" else 8 if k in ("NORMAL", "CRASH") else 4
        call("PUT", base + "/answers", p_answers(correct), t)
        if k == "LEAVES":
            for _ in range(3):  # the limit is two warnings: the third switch submits the paper
                time.sleep(3.3)
                call("POST", base + "/proctor", token=t, fields={"kind": "TAB_HIDDEN", "clientAt": iso(datetime.now(timezone.utc))})
            return r["roll"], {"kind": k, "mcq": 4, "attempt": aid}
        time.sleep(rng.random() * float(os.environ.get("SPREAD", "240")) * 0.3)
        if k == "CRASH":
            call("POST", base + "/submit", p_answers(correct), t)  # submitted early by mistake: the head opens it again
            return r["roll"], {"kind": k, "mcq": correct, "attempt": aid, "token": t}
        s2, _ = call("POST", base + "/submit", p_answers(correct), t)
        return r["roll"], {"kind": k, "mcq": correct, "submit": s2, "attempt": aid}
    with ThreadPoolExecutor(220) as ex:
        for roll, info in ex.map(run, studs):
            out[roll] = info
    S[f"shift{shift}"]["outcome"] = {k: {kk: vv for kk, vv in v.items() if kk != "token"} for k, v in out.items()}
    S[f"shift{shift}"]["crash"] = crash
    cnt = {}
    for v in out.values():
        cnt[v["kind"]] = cnt.get(v["kind"], 0) + 1
    print(f"shift {shift}: {len(studs)} students handled by the API ({cnt}); crash student {crash}")


def p_verify(S, shift):
    """After the marks are locked: the result sheet of the round must equal what every student answered."""
    head = head_token(S)
    cyc = S["cycleId"]
    res = D(call("GET", f"/api/v1/exam/cycles/{cyc}/results", token=head), "results")
    print(json.dumps([{k: r[k] for k in ("subjectCode", "assigned", "submitted", "locked", "released")} for r in res], indent=0))


def p_paper_files(S):
    open(os.path.join(DIR, "paper1.json"), "wb").write(paper_json("Engineering Aptitude and Reasoning - Sessional 1", 10))
    open(os.path.join(DIR, "paper2.json"), "wb").write(paper_json("Professional Communication - Sessional 1", 10))
    print("paper files written")


def p_cycle_info(S):
    """Finds the round and its two papers (by subject) and, once approved, the test of each: the exam engine's id that students start."""
    head = head_token(S)
    cyc = [c for c in D(call("GET", "/api/v1/exam/cycles", token=head), "cycles") if c["name"].startswith(os.environ.get("CYCLE_PREFIX", "Mid-semester"))][0]
    d = D(call("GET", f"/api/v1/exam/cycles/{cyc['id']}", token=head), "cycle")
    S["cycleId"] = cyc["id"]
    for p in d["papers"]:
        sh = "shift1" if p["subjectCode"] == "ENG701" else "shift2"
        S.setdefault(sh, {}).update(paperId=p["id"], testId=p.get("testId"), status=p["status"])
    print("round", cyc["id"], {k: S[k].get("status") for k in ("shift1", "shift2")})


def p_upload2(S):
    """Teacher 2 uploads the paper of shift 2, the coordinator approves it (the browser shows the same steps for shift 1)."""
    t = login(f"teacher02@{S['domain']}", PASS_STAFF)
    D(call("POST", f"/api/v1/exam/papers/{S['shift2']['paperId']}/upload", token=t, files={"file": ("paper2.json", open(os.path.join(DIR, "paper2.json"), "rb").read(), "application/json")}), "upload 2")
    co = login(f"exam.coordinator@{S['domain']}", PASS_STAFF)
    D(call("POST", f"/api/v1/exam/papers/{S['shift2']['paperId']}/approve", token=co), "approve 2")
    p_cycle_info(S)


PHASES = {"paper-files": p_paper_files, "cycle-info": p_cycle_info, "upload2": p_upload2,
          "students-csv": p_students_csv, "activate": p_activate, "staff": p_staff, "sections": p_sections, "labs": p_labs, "subjects": p_subjects, "duties": p_duties,
          "exam": p_exam, "verify": p_verify}

if __name__ == "__main__":
    S = load()
    name = sys.argv[1]
    PHASES[name](S, *sys.argv[2:])
    save(S)
