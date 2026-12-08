#!/usr/bin/env python3
"""
Year of study across different programmes in one college: B.Tech (4 years), integrated M.Tech and B.Arch (5), MBA (2), a passed-out batch, and a group of
lateral-entry students whose course length the examination office sets by hand. One exam round, a paper per department and batch, students writing at the
same time. The year of study of every student is worked out here, apart from the system, and then compared with what the live board says.

  python3 scripts/e2e_exam_years_test.py [http://localhost:8092] [--window 45] [--duration 40] [--out DIR]

Writes DIR/state.json (the browser script reads it: every student with the year he or she must have).
"""
import argparse, json, os, random, sys, time
from concurrent.futures import ThreadPoolExecutor
from datetime import date, datetime, timedelta, timezone

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8092")
ap.add_argument("--window", type=int, default=45)
ap.add_argument("--duration", type=int, default=40)
ap.add_argument("--lead", type=float, default=1.0)
ap.add_argument("--out", default=os.path.expanduser("~/proveyu-test-stack/live/years"))
a = ap.parse_args()
sys.argv = [sys.argv[0], a.base, "--out", a.out]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import e2e_exam_live_test as T  # noqa: E402

random.seed(21)
S = T.S
STAMP = time.strftime("%m%d%H%M")
DOMAIN = f"yr{STAMP}.edu.in"
NOW = date.today()
START = NOW.year if NOW.month >= 6 else NOW.year - 1  # the academic year that is on (June to May)
LENGTH = {"B.Tech": 4, "Integrated M.Tech": 5, "MBA": 2, "B.Arch": 5}


def expected_year(batch, degree, override=None):
    """The rule, written again here on its own: the year of study of a student of this batch and degree today."""
    d = override or LENGTH[degree]
    if batch <= START:
        return 0
    return max(1, min(d, d - (batch - (START + 1))))


# (department, degree, batch, how many, course length set by the office)
GROUPS = [
    ("CSE", "B.Tech", START + 1, 50, None), ("CSE", "B.Tech", START + 2, 50, None), ("CSE", "B.Tech", START + 3, 50, None), ("CSE", "B.Tech", START + 4, 50, None),
    ("CSE", "B.Tech", START, 20, None),                                   # passed out
    ("CSE", "Integrated M.Tech", START + 1, 30, None), ("CSE", "Integrated M.Tech", START + 5, 30, None),
    ("IT", "B.Tech", START + 1, 50, None), ("IT", "B.Tech", START + 2, 50, None), ("IT", "B.Tech", START + 3, 50, None), ("IT", "B.Tech", START + 4, 50, None),
    ("IT", "B.Tech", START + 2, 20, 3),                                    # lateral entry: three years are left, so batch +2 is their 2nd year
    ("MBA", "MBA", START + 1, 40, None), ("MBA", "MBA", START + 2, 40, None),
    ("ARCH", "B.Arch", START + 1, 30, None), ("ARCH", "B.Arch", START + 2, 30, None),
]
DEPTS = {"CSE": "Computer Science & Engineering", "IT": "Information Technology", "MBA": "Management Studies", "ARCH": "Architecture"}
LIGHT = T.PROCTOR["ECE"]
PROC = {**{c: T.PROCTOR[c] for c in ("CSE", "IT")}, "MBA": LIGHT, "ARCH": LIGHT}


def setup():
    print(f"== Setup: programmes mixed in one college (academic year {START}-{START + 1}) ==", flush=True)
    admin = T.login(*T.ADMIN)
    reg = T.D(T.call("POST", "/api/v1/college/auth/register", {"collegeName": f"Lakeshore University {STAMP}", "aicteCode": f"AICTE-YR-{STAMP}", "university": "University of Pune",
                                                                "city": "Pune", "state": "Maharashtra", "emailDomain": DOMAIN, "website": f"https://{DOMAIN}", "tpoName": "Dr. Leena Rao",
                                                                "tpoPhone": "94" + str(int(time.time()))[-8:], "tpoEmail": f"tpo@{DOMAIN}", "password": "Demo@1234", "acceptTerms": True}), "register")
    T.D(T.call("POST", "/api/v1/auth/verify-email", {"token": reg["devVerificationToken"]}), "verify")
    tpo = T.login(f"tpo@{DOMAIN}", "Demo@1234")
    college = T.D(T.call("GET", "/api/v1/college/settings/profile", token=tpo), "profile")["collegeId"]
    branch = {c: T.D(T.call("POST", "/api/v1/college/settings/branches", {"code": c, "name": n}, tpo), "branch")["id"] for c, n in DEPTS.items()}
    base_phone = int(time.time()) % 10000
    jobs = []
    for gi, (dept, degree, batch, n, override) in enumerate(GROUPS):
        for i in range(n):
            jobs.append((len(jobs), gi, i, dept, degree, batch, override))
    first = ["Aarav", "Diya", "Kabir", "Meera", "Rohan", "Isha", "Yash", "Tara", "Arjun", "Neha", "Dev", "Riya", "Om", "Zoya", "Kiran", "Anaya"]

    def make(j):
        n, gi, i, dept, degree, batch, override = j
        tag = f"{dept}{gi:02d}{i:03d}"
        st = T.D(T.call("POST", "/api/v1/college/students", {"rollNumber": tag, "firstName": first[n % len(first)], "lastName": f"Student{n}", "email": f"{tag.lower()}@{DOMAIN}",
                                                             "phone": f"9{base_phone:04d}{n:05d}", "gender": "Female" if n % 2 else "Male", "branchId": branch[dept], "batchYear": batch,
                                                             "degree": degree, "cgpa": 7.5, "tenthPercent": 80, "twelfthPercent": 75, "activeBacklogs": 0, "gapYears": 0, "skills": ["Java"]}, tpo), f"student {n}")
        T.set_password(st["email"], T.PASS_STUDENT)
        y = expected_year(batch, degree, override)
        return {"i": n, "branch": dept, "batch": batch, "degree": degree, "override": override, "roll": tag, "email": st["email"], "id": st["id"], "name": f"{first[n % len(first)]} Student{n}",
                "expY": y, "expF": y != 0 and y == (override or LENGTH[degree]), "group": gi}
    with ThreadPoolExecutor(24) as ex:
        students = list(ex.map(make, jobs))
    print(f"   {len(students)} students", flush=True)
    T.D(T.call("POST", "/api/v1/admin/exam-users", {"collegeId": college, "fullName": "Dr. Ravi Menon", "email": f"exam.head@{DOMAIN}", "designation": "Controller of Examinations", "password": T.PASS_STAFF}, admin), "head")
    head = T.login(f"exam.head@{DOMAIN}", T.PASS_STAFF)
    depts = {d["code"]: d["id"] for d in T.D(T.call("GET", "/api/v1/exam/departments", token=head), "departments")}
    staff = [(f"exam.coordinator@{DOMAIN}", "Sneha Kulkarni", "EXAM_COORDINATOR", []), (f"exam.dean@{DOMAIN}", "Prof. Arun Shah", "DEAN", [])]
    for c in DEPTS:
        staff += [(f"hod.{c.lower()}@{DOMAIN}", f"Dr. HOD {c}", "HOD", [c]), (f"teacher.{c.lower()}@{DOMAIN}", f"Prof. Teacher {c}", "TEACHER", [c])]
    members = {}
    for email, name, role, codes in staff:
        r = T.D(T.call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": role.title(), "departmentIds": [depts[x] for x in codes]}, head), "staff")
        members[email] = r["staff"]["memberId"]
        T.set_password(email, T.PASS_STAFF)
    tok = {e: T.login(e, T.PASS_STAFF) for e, *_ in staff}
    tok["head"] = head
    # the length the office sets for the lateral-entry students (by roll number, through the portal)
    lateral = [s["roll"] for s in students if s["override"]]
    r = T.D(T.call("POST", "/api/v1/exam/students/assign", {"rolls": lateral, "courseYears": 3}, head), "course length")
    T.chk(f"the examination office set the course length of {len(lateral)} lateral-entry students", r["updated"] == len(lateral), r)
    # sections (A) and the semester each student is in now (2 x year - 1; a passed-out batch gets 8)
    for dept in DEPTS:
        for b in sorted({s["batch"] for s in students if s["branch"] == dept}):
            T.D(T.call("POST", "/api/v1/exam/sections", {"branchId": depts[dept], "batchYear": b, "names": ["A"]}, head), "sections")
    secs = {(x["branchCode"], x["batchYear"]): x["id"] for x in T.D(T.call("GET", "/api/v1/exam/sections", token=head), "sections")}
    sems = set()
    for dept in DEPTS:
        for b in sorted({s["batch"] for s in students if s["branch"] == dept}):
            for sem in sorted({(2 * s["expY"] - 1) if s["expY"] else 8 for s in students if s["branch"] == dept and s["batch"] == b}):
                ids = [s["id"] for s in students if s["branch"] == dept and s["batch"] == b and ((2 * s["expY"] - 1) if s["expY"] else 8) == sem]
                for k in range(0, len(ids), 200):
                    T.D(T.call("POST", "/api/v1/exam/students/assign", {"studentIds": ids[k:k + 200], "sectionId": secs[(dept, b)], "semester": sem}, head), "assign")
                sems.add((dept, sem))
    for dept, sem in sorted(sems):
        T.D(T.call("POST", "/api/v1/exam/subjects", {"code": f"{dept}{sem}01", "name": f"{DEPTS[dept].split(' &')[0]} Sem {sem}", "branchId": depts[dept], "semester": sem, "elective": False}, head), "subject")
    subj = {}
    for x in T.D(T.call("GET", "/api/v1/exam/subjects", token=head), "subjects"):
        dept = next(d for d in DEPTS if x["code"].startswith(d))
        subj[x["code"]] = x["id"]
        T.D(T.call("PUT", f"/api/v1/exam/subjects/{x['id']}/teachers", {"memberIds": [members[f"teacher.{dept.lower()}@{DOMAIN}"]]}, head), "teachers")
    S.update(domain=DOMAIN, collegeId=college, staffPass=T.PASS_STAFF, studentPass=T.PASS_STUDENT, depts=depts, subjects=subj, students=students, start=START)
    return tok


def build(tok):
    print("== One exam round: a paper for every department and batch ==", flush=True)
    head, coord = tok["head"], tok[f"exam.coordinator@{DOMAIN}"]
    cid = T.D(T.call("POST", "/api/v1/exam/cycles", {"name": "Sessional 1", "kind": "SESSIONAL_1", "academicYear": f"{START}-{str(START + 1)[2:]}"}, head), "cycle")["id"]
    start = datetime.now(timezone.utc) + timedelta(minutes=a.lead)
    end = start + timedelta(minutes=a.window)
    papers = {}
    pairs = sorted({(s["branch"], s["batch"]) for s in S["students"]})
    for dept, b in pairs:
        # the semester of this department and batch: the one most of its students are in
        sems = [((2 * s["expY"] - 1) if s["expY"] else 8) for s in S["students"] if s["branch"] == dept and s["batch"] == b]
        sem = max(set(sems), key=sems.count)
        pr = PROC[dept]
        body = {"subjectId": S["subjects"][f"{dept}{sem}01"], "startsAt": T.iso(start), "endsAt": T.iso(end), "audience": [{"branchId": S["depts"][dept], "batchYear": b, "sectionIds": []}],
                "proctoring": {"camera": pr[0], "voice": pr[1], "tabSwitch": pr[2], "screen": pr[3], "fullscreen": pr[4], "maxTabWarnings": pr[5] or 5, "maxAiWarnings": pr[6]}}
        pid = T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, head), f"paper {dept} {b}")["id"]
        papers[f"{dept}-{b}"] = pid
        t = tok[f"teacher.{dept.lower()}@{DOMAIN}"]
        T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/upload", token=t, files={"file": (f"{dept}{b}.json", T.paper_json(f"Sessional 1 {dept} {b}", a.duration), "application/json")}), "upload")
        T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/approve", token=coord), "approve")
    chk_ = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}/check", token=head), "check")
    T.chk(f"publish check is ready: {len(papers)} papers, {len(S['students'])} students", chk_["ready"] and chk_["totalStudents"] == len(S["students"]), (chk_["ready"], chk_["totalStudents"], chk_["blockers"][:2]))
    T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=coord), "publish")
    det = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}", token=head), "detail")
    byid = {p["id"]: p for p in det["papers"]}
    S.update(cycleId=cid, startsAt=T.iso(start), endsAt=T.iso(end), papers=papers, testIds={k: byid[v]["testId"] for k, v in papers.items()})
    T.save_state()


def verify_board(tok):
    """What the board says about every student, against what the rule says here."""
    print("== The live board against the rule ==", flush=True)
    b = T.D(T.call("GET", "/api/v1/exam/live/board?cells=true", token=tok["head"]), "board")
    cells = {(c["r"]): c for c in b["cells"]}
    T.chk("the board holds every student", len(cells) == len(S["students"]), (len(cells), len(S["students"])))
    bad = [(s["roll"], s["degree"], s["batch"], s["expY"], cells[s["roll"]]["y"]) for s in S["students"] if s["roll"] in cells and (cells[s["roll"]]["y"] != s["expY"] or cells[s["roll"]]["f"] != s["expF"] or cells[s["roll"]]["b"] != s["batch"])]
    T.chk("every student's batch, year of study and final-year flag equal the rule written here", not bad, bad[:4])
    progs = b["programmes"]
    badp = [(s["roll"], progs[cells[s["roll"]]["g"]], s["degree"]) for s in S["students"] if s["roll"] in cells and progs[cells[s["roll"]]["g"]] != s["degree"]]
    T.chk("every student's programme is the degree written on the record", not badp, badp[:3])
    T.chk("the programmes are exactly the degrees of the college", sorted(progs) == sorted({s["degree"] for s in S["students"]}), progs)
    # the HOD of MBA sees only MBA, with the years of his own students
    hb = T.D(T.call("GET", "/api/v1/exam/live/board?cells=true", token=tok[f"hod.mba@{DOMAIN}"]), "hod board")
    mine = [s for s in S["students"] if s["branch"] == "MBA"]
    T.chk("HOD of MBA: only MBA students, only the MBA programme", len(hb["cells"]) == len(mine) and {hb["programmes"][c["g"]] for c in hb["cells"]} == {"MBA"}, (len(hb["cells"]), hb["programmes"]))
    T.chk("HOD of MBA: years are 1 and 2 (final year for batch +1)", {(c["y"], c["f"]) for c in hb["cells"]} == {(2, True), (1, False)}, sorted({(c["y"], c["f"]) for c in hb["cells"]}))
    # the Students page agrees with the board
    p = T.D(T.call("GET", "/api/v1/exam/students?size=200&batchYear=" + str(START + 2) + "&branchId=" + S["depts"]["IT"], token=tok["head"]), "students")
    lateral = [r for r in p["content"] if r["courseYearsSet"]]
    T.chk("the Students page shows the 20 lateral-entry students with their length 3 and year 2", len(lateral) == 20 and all(r["courseYears"] == 3 and r["yearOfStudy"] == 2 for r in lateral), (len(lateral), lateral[:1]))


def plan():
    jobs = []
    for s in S["students"]:
        if random.random() < 0.12:
            s["plan"] = "ABSENT"; continue
        st = random.uniform(0, 90)
        jobs.append((st, "start", s))
        s["plan"] = "NORMAL"
        if random.random() < 0.55:
            sub = random.uniform(240, 900)
            jobs.append((st + 60, "save", s))
            jobs.append((sub, "submit", s)); s["plan"] = "DONE"
        else:
            for k in range(1, 6):
                jobs.append((st + 120 * k, "save", s))
        if random.random() < 0.10:
            jobs.append((st + 45, "leave", s))
    return sorted(jobs, key=lambda j: j[0])


def act(job):
    _, what, s = job
    t = s.get("token")
    tid = S["testIds"][f"{s['branch']}-{s['batch']}"]
    try:
        if what == "start":
            r = T.call("POST", f"/api/v1/college/student/prep/tests/{tid}/start", token=t)
            if r[0] == 200:
                s["attempt"] = r[1]["data"]["attemptId"]
            return
        aid = s.get("attempt")
        if not aid:
            return
        base = f"/api/v1/college/student/prep/attempts/{aid}"
        if what == "save":
            T.call("PUT", base + "/answers", T.answers_for(random.randint(1, 4)), t)
        elif what == "leave":
            T.call("POST", base + "/proctor", token=t, fields={"kind": "TAB_HIDDEN"})
        elif what == "submit":
            T.call("POST", base + "/submit", T.answers_for(random.randint(1, 4)), t)
    except Exception as e:
        s["err"] = repr(e)[:100]


def run(tok):
    with ThreadPoolExecutor(24) as ex:
        for s, t in zip(S["students"], ex.map(lambda s: T.login(s["email"], T.PASS_STUDENT), S["students"])):
            s["token"] = t
    T.chk(f"all {len(S['students'])} students signed in", all(s["token"] for s in S["students"]))
    T.save_state()
    jobs = plan()
    print(f"   LOGIN NOW: domain {DOMAIN}; exam {S['startsAt']} to {S['endsAt']}", flush=True)
    T.wait_until(S["startsAt"], "exam start")
    t0 = time.time()
    pool = ThreadPoolExecutor(30)
    i, verified = 0, False
    while i < len(jobs) or time.time() - t0 < a.window * 60 + 30:
        now = time.time() - t0
        while i < len(jobs) and jobs[i][0] <= now:
            pool.submit(act, jobs[i]); i += 1
        if not verified and now > 100:
            verified = True
            time.sleep(5)
            verify_board(tok)
        time.sleep(0.5)
    pool.shutdown(wait=True)


if __name__ == "__main__":
    try:
        tok = setup()
        build(tok)
        run(tok)
    finally:
        T.write_report()
        T.save_state()
