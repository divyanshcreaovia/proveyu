#!/usr/bin/env python3
"""
One Sessional 1 for several batches at once: a new college with 5 departments and N batches of 500 students each (default 2026-2029, 2000 students),
sections A and B in every department of every batch, a subject per department and semester, and ONE exam round with a paper for every department of
every batch (20 papers). The students write at the same time with a realistic mix; the exam stays on for --window minutes so a person can sign in and look.

  python3 scripts/e2e_exam_batches_test.py [http://localhost:8092] [--batches 2026,2027,2028,2029] [--per-batch 500] [--lead 1] [--window 60] [--duration 50] [--spread 2400] [--out DIR]

Writes DIR/state.json and DIR/report.md. Each batch is checked on its own at the end (every batch has its papers, students, scores and results).
"""
import argparse, json, os, random, sys, time
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8092")
ap.add_argument("--batches", default="2026,2027,2028,2029")
ap.add_argument("--per-batch", type=int, default=500)
ap.add_argument("--lead", type=float, default=1.0)
ap.add_argument("--window", type=int, default=60)
ap.add_argument("--duration", type=int, default=50)
ap.add_argument("--spread", type=int, default=2400)
ap.add_argument("--reuse", default="", help="state dir of an earlier run: skip creating the college and students, plan a new round for the same students")
ap.add_argument("--round", default="Sessional 1", help="name of the exam round")
ap.add_argument("--out", default=os.path.expanduser("~/proveyu-test-stack/live/batches"))
a = ap.parse_args()
sys.argv = [sys.argv[0], a.base, "--out", a.out]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import e2e_exam_live_test as T  # noqa: E402  (call, D, login, set_password, paper_json, answers_for, chk, iso, wait_until, PROCTOR, BRANCHES)

random.seed(5)
BATCHES = [int(x) for x in a.batches.split(",")]
S = T.S
STAMP = time.strftime("%m%d%H%M")
DOMAIN = f"bt{STAMP}.edu.in"
DEPT = [c for c, _ in T.BRANCHES]
# the semester of each batch in the current academic year (the batch that passes out this year is in semester 7, the one before it in 5 ...); a batch whose year has gone by gets 8
SEM = {b: (8 if b <= BATCHES[0] and b <= 2026 else max(1, 7 - 2 * (b - 2027))) for b in BATCHES}


def setup():
    print(f"== Setup: one college, 5 departments, batches {BATCHES} x {a.per_batch} students ==", flush=True)
    admin = T.login(*T.ADMIN)
    reg = T.D(T.call("POST", "/api/v1/college/auth/register", {"collegeName": f"Greenfield College of Engineering {STAMP}", "aicteCode": f"AICTE-BT-{STAMP}", "university": "University of Pune",
                                                                "city": "Pune", "state": "Maharashtra", "emailDomain": DOMAIN, "website": f"https://{DOMAIN}", "tpoName": "Dr. Smita Rao",
                                                                "tpoPhone": "95" + str(int(time.time()))[-8:], "tpoEmail": f"tpo@{DOMAIN}", "password": "Demo@1234", "acceptTerms": True}), "register")
    T.D(T.call("POST", "/api/v1/auth/verify-email", {"token": reg["devVerificationToken"]}), "verify")
    tpo = T.login(f"tpo@{DOMAIN}", "Demo@1234")
    college = T.D(T.call("GET", "/api/v1/college/settings/profile", token=tpo), "profile")["collegeId"]
    branch = {c: T.D(T.call("POST", "/api/v1/college/settings/branches", {"code": c, "name": n}, tpo), "branch")["id"] for c, n in T.BRANCHES}
    first = ["Aarav", "Vivaan", "Aditya", "Vihaan", "Arjun", "Sai", "Reyansh", "Ayaan", "Krishna", "Ishaan", "Ananya", "Diya", "Saanvi", "Aadhya", "Pari", "Anika", "Navya", "Myra", "Sara", "Ira",
             "Kabir", "Rohan", "Neha", "Pooja", "Siddharth", "Tara", "Meera", "Yash", "Dev", "Zoya", "Om", "Riya", "Kiran", "Nikhil", "Isha", "Varun", "Tanvi", "Harsh", "Mihir", "Anaya"]
    last = ["Sharma", "Patil", "Iyer", "Reddy", "Gupta", "Khan", "Joshi", "Menon", "Das", "Nair", "Kulkarni", "Singh", "Rao", "Shah", "Pawar", "Bose", "Verma", "Ghosh"]
    base_phone = int(time.time()) % 10000
    jobs = [(b, i) for b in BATCHES for i in range(a.per_batch)]

    def make(job):
        n, (b, i) = job[0], job[1]
        c = DEPT[i % 5]
        j = i // 5
        fn, ln = first[(n * 7) % len(first)], last[(n * 3 + b) % len(last)]
        st = T.D(T.call("POST", "/api/v1/college/students", {"rollNumber": f"{b % 100}{c}{j + 1:04d}", "firstName": fn, "lastName": ln, "email": f"s{b}{i:04d}.{c.lower()}@{DOMAIN}",
                                                             "phone": f"9{base_phone:04d}{n:05d}", "gender": "Female" if n % 2 else "Male", "branchId": branch[c], "batchYear": b, "degree": "B.Tech",
                                                             "cgpa": 7.5, "tenthPercent": 80, "twelfthPercent": 75, "activeBacklogs": 0, "gapYears": 0, "skills": ["Java"]}, tpo), f"student {n}")
        T.set_password(st["email"], T.PASS_STUDENT)
        return {"i": n, "branch": c, "batch": b, "sec": "A" if j % 2 == 0 else "B", "email": st["email"], "name": f"{fn} {ln}", "id": st["id"], "roll": f"{b % 100}{c}{j + 1:04d}"}
    t0 = time.time()
    with ThreadPoolExecutor(24) as ex:
        students = list(ex.map(make, list(enumerate(jobs))))
    print(f"   {len(students)} students in {time.time() - t0:.0f}s", flush=True)
    T.D(T.call("POST", "/api/v1/admin/exam-users", {"collegeId": college, "fullName": "Dr. Anil Deshmukh", "email": f"exam.head@{DOMAIN}", "designation": "Controller of Examinations", "password": T.PASS_STAFF}, admin), "head")
    head = T.login(f"exam.head@{DOMAIN}", T.PASS_STAFF)
    depts = {d["code"]: d["id"] for d in T.D(T.call("GET", "/api/v1/exam/departments", token=head), "departments")}
    staff = [(f"exam.coordinator@{DOMAIN}", "Sneha Kulkarni", "EXAM_COORDINATOR", []), (f"exam.dean@{DOMAIN}", "Prof. Arun Shah", "DEAN", [])]
    for c in DEPT:
        staff += [(f"hod.{c.lower()}@{DOMAIN}", f"Dr. HOD {c}", "HOD", [c]), (f"teacher.{c.lower()}@{DOMAIN}", f"Prof. Teacher {c}", "TEACHER", [c])]
    members = {}
    for email, name, role, codes in staff:
        r = T.D(T.call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": role.title(), "departmentIds": [depts[x] for x in codes]}, head), "staff")
        members[email] = r["staff"]["memberId"]
        T.set_password(email, T.PASS_STAFF)
    tok = {e: T.login(e, T.PASS_STAFF) for e, *_ in staff}
    tok["head"] = head
    # sections A and B of every department and batch, students in them, semester by batch
    for c in DEPT:
        for b in BATCHES:
            T.D(T.call("POST", "/api/v1/exam/sections", {"branchId": depts[c], "batchYear": b, "names": ["A", "B"]}, head), "sections")
    secs = {(x["branchCode"], x["batchYear"], x["name"]): x["id"] for x in T.D(T.call("GET", "/api/v1/exam/sections", token=head), "sections")}
    for c in DEPT:
        for b in BATCHES:
            for sec in ("A", "B"):
                ids = [s["id"] for s in students if s["branch"] == c and s["batch"] == b and s["sec"] == sec]
                for k in range(0, len(ids), 200):
                    T.D(T.call("POST", "/api/v1/exam/students/assign", {"studentIds": ids[k:k + 200], "sectionId": secs[(c, b, sec)], "semester": SEM[b]}, head), "assign")
    # a subject per department and semester, taught by the department's teacher
    subj = {}
    sems = sorted(set(SEM.values()))
    for c in DEPT:
        for sm in sems:
            T.D(T.call("POST", "/api/v1/exam/subjects", {"code": f"{c}{sm}01", "name": f"{dict(T.BRANCHES)[c].split(' &')[0]} Sem {sm}", "branchId": depts[c], "semester": sm, "elective": False}, head), "subject")
    for x in T.D(T.call("GET", "/api/v1/exam/subjects", token=head), "subjects"):
        c = next((d for d in DEPT if x["code"].startswith(d)), None)
        subj[x["code"]] = x["id"]
        T.D(T.call("PUT", f"/api/v1/exam/subjects/{x['id']}/teachers", {"memberIds": [members[f"teacher.{c.lower()}@{DOMAIN}"]]}, head), "teachers")
    S.update(domain=DOMAIN, collegeId=college, staffPass=T.PASS_STAFF, studentPass=T.PASS_STUDENT, depts=depts, subjects=subj, students=students, batches=BATCHES, sem=SEM)
    return tok


def build(tok):
    print("== Sessional 1: a paper for every department of every batch ==", flush=True)
    head, coord = tok["head"], tok[f"exam.coordinator@{DOMAIN}"]
    cid = T.D(T.call("POST", "/api/v1/exam/cycles", {"name": a.round, "kind": "SESSIONAL_1", "academicYear": "2026-27"}, head), "cycle")["id"]
    start = datetime.now(timezone.utc) + timedelta(minutes=a.lead)
    end = start + timedelta(minutes=a.window)
    papers = {}
    for b in BATCHES:
        for c in DEPT:
            pr = T.PROCTOR[c]
            body = {"subjectId": S["subjects"][f"{c}{SEM[b]}01"], "startsAt": T.iso(start), "endsAt": T.iso(end), "audience": [{"branchId": S["depts"][c], "batchYear": b, "sectionIds": []}],
                    "proctoring": {"camera": pr[0], "voice": pr[1], "tabSwitch": pr[2], "screen": pr[3], "fullscreen": pr[4], "maxTabWarnings": pr[5], "maxAiWarnings": pr[6]}}
            pid = T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, head), f"paper {c} {b}")["id"]
            papers[f"{c}-{b}"] = pid
    # one upload per paper by the teacher of the subject, then approval
    with ThreadPoolExecutor(8) as ex:
        def up(item):
            key, pid = item
            c = key.split("-")[0]
            t = tok[f"teacher.{c.lower()}@{DOMAIN}"]
            T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/upload", token=t, files={"file": (key + ".json", T.paper_json(f"{a.round} {key}", a.duration), "application/json")}), "upload")
            T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/approve", token=coord), "approve")
        list(ex.map(up, papers.items()))
    chk_ = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}/check", token=head), "check")
    T.chk(f"publish check is ready: {len(papers)} papers, {len(S['students'])} students", chk_["ready"] and chk_["totalStudents"] == len(S["students"]), (chk_["ready"], chk_["totalStudents"], chk_["blockers"][:3]))
    T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=coord), "publish")
    det = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}", token=head), "detail")
    byid = {p["id"]: p for p in det["papers"]}
    T.chk("every one of the papers has its test and 100 students", all(byid[pid].get("testId") and byid[pid]["students"] == a.per_batch // 5 for pid in papers.values()), [(k, byid[v]["students"]) for k, v in papers.items() if byid[v]["students"] != a.per_batch // 5][:3])
    S.update(cycleId=cid, startsAt=T.iso(start), endsAt=T.iso(end), papers=papers, testIds={k: byid[v]["testId"] for k, v in papers.items()})
    T.save_state()


def plan():
    jobs = []
    for s in S["students"]:
        r = random.random()
        if r < 0.06:
            s["plan"] = "ABSENT"; continue
        st = random.uniform(0, 150)
        jobs.append((st, "start", s))
        if r < 0.10:
            s["plan"] = "IDLE"; continue
        s["plan"] = "NORMAL"
        sub = random.uniform(300, min(a.spread, a.duration * 60 - 30))
        for k in range(1, 4):
            jobs.append((st + (sub - st) * k / 4, "save", s))
        if random.random() < 0.12:
            jobs.append((random.uniform(st + 30, sub - 10), "leave", s)); s["plan"] = "LEAVE1"
        elif random.random() < 0.045:
            t1 = random.uniform(st + 30, sub - 40)
            for k in range(3):
                jobs.append((t1 + k * 6, "leave", s))
            s["plan"] = "LEAVE3"
        if s["branch"] == "CSE" and random.random() < 0.15:
            jobs.append((random.uniform(st + 20, sub - 20), "camera", s)); s["plan"] += "+CAM"
        jobs.append((sub, "submit", s))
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
                if (r[1]["data"].get("proctoring") or {}).get("camera"):
                    T.call("POST", f"/api/v1/college/student/prep/attempts/{s['attempt']}/consent", token=t)
            else:
                s["err"] = f"start {r[0]}"
            return
        aid = s.get("attempt")
        if not aid:
            return
        base = f"/api/v1/college/student/prep/attempts/{aid}"
        if what == "save":
            T.call("PUT", base + "/answers", T.answers_for(random.randint(1, 4)), t)
        elif what == "leave":
            T.call("POST", base + "/proctor", token=t, fields={"kind": "TAB_HIDDEN"})
        elif what == "camera":
            T.call("POST", base + "/proctor/ai", token=t, fields={"kind": random.choice(["NO_FACE", "MULTIPLE_FACES", "LOOKING_AWAY"])}, files={"snapshot": ("a.jpg", T.png(), "image/jpeg")})
        elif what == "submit":
            T.call("POST", base + "/submit", T.answers_for(random.randint(1, 4)), t)
    except Exception as e:
        s["err"] = repr(e)[:120]


def run(tok):
    head = tok["head"]
    print("== Signing in the students ==", flush=True)
    with ThreadPoolExecutor(24) as ex:
        for s, t in zip(S["students"], ex.map(lambda s: T.login(s["email"], T.PASS_STUDENT), S["students"])):
            s["token"] = t
    T.chk(f"all {len(S['students'])} students signed in", all(s["token"] for s in S["students"]))
    T.save_state()
    jobs = plan()
    print(f"   {len(jobs)} actions planned; absent {sum(1 for s in S['students'] if s['plan'] == 'ABSENT')}, idle {sum(1 for s in S['students'] if s['plan'] == 'IDLE')}", flush=True)
    print(f"   LOGIN NOW. Exam on from {S['startsAt']} to {S['endsAt']}; domain {DOMAIN}", flush=True)
    T.wait_until(S["startsAt"], "exam start")
    t0 = time.time()
    pool = ThreadPoolExecutor(40)
    i, next_m, checked = 0, 0, False
    while i < len(jobs) or time.time() - t0 < a.window * 60 + 60:
        now = time.time() - t0
        while i < len(jobs) and jobs[i][0] <= now:
            pool.submit(act, jobs[i]); i += 1
        if now >= next_m:
            r = T.call("GET", "/api/v1/exam/live/board?cells=true", token=head)
            if r[0] == 200:
                b = r[1]["data"]
                print(f"   t+{now:4.0f}s board: papers {len(b['papers'])} writing {b['writing']} idle {b['idle']} submitted {b['submitted']} not started {b['notStarted']} flagged {b['flagged']}", flush=True)
                if not checked and now > 240:
                    checked = True
                    T.chk("board holds every student of every batch", b["total"] == len(S["students"]) and len(b["cells"]) == len(S["students"]), b["total"])
                    T.chk(f"board has all {len(BATCHES) * 5} papers", len(b["papers"]) == len(BATCHES) * 5, len(b["papers"]))
                    hb = T.call("GET", "/api/v1/exam/live/board?cells=true", token=tok[f"hod.cse@{DOMAIN}"])[1]["data"]
                    T.chk(f"HOD CSE sees only CSE: {a.per_batch // 5 * len(BATCHES)} students, {len(BATCHES)} papers", hb["total"] == a.per_batch // 5 * len(BATCHES) and len(hb["papers"]) == len(BATCHES) and [d["code"] for d in hb["depts"]] == ["CSE"], (hb["total"], len(hb["papers"])))
            next_m = now + 30
        time.sleep(0.3)
    pool.shutdown(wait=True)
    time.sleep(70)  # the timer sweeper closes the idle ones
    b = T.call("GET", "/api/v1/exam/live/board?cells=true", token=head)[1]["data"]
    T.chk("after the window and the sweeper: nobody writing or idle", b["writing"] + b["idle"] == 0, (b["writing"], b["idle"]))
    # every batch on its own: its students, its attempts, its papers
    for bt in BATCHES:
        mine = [s for s in S["students"] if s["batch"] == bt]
        absent = sum(1 for s in mine if s["plan"] == "ABSENT")
        started = [s for s in mine if s.get("attempt")]
        T.chk(f"batch {bt}: {len(started)} of {len(mine)} students wrote ({absent} absent)", len(started) == len(mine) - absent, (len(started), absent))
        rows = 0
        for c in DEPT:
            m = T.D(T.call("GET", f"/api/v1/exam/papers/{S['papers'][f'{c}-{bt}']}/monitor", token=head), "monitor")
            rows += m["submitted"]
        T.chk(f"batch {bt}: {len(started)} submitted on the papers of its 5 departments", rows == len(started), (rows, len(started)))


def report():
    T.write_report()


def reuse():
    """Same college and students, a new round: sign the staff in again and clear what the students did the last time."""
    global DOMAIN
    S.update(json.load(open(os.path.join(a.reuse, "state.json"))))
    DOMAIN = S["domain"]
    for x in S["students"]:
        for k in ("attempt", "err", "plan", "token"):
            x.pop(k, None)
    tok = {"head": T.login(f"exam.head@{DOMAIN}", S["staffPass"])}
    for e in [f"exam.coordinator@{DOMAIN}", f"exam.dean@{DOMAIN}"] + [f"{r}.{c.lower()}@{DOMAIN}" for c in DEPT for r in ("hod", "teacher")]:
        tok[e] = T.login(e, S["staffPass"])
    print(f"== Same college {DOMAIN}, {len(S['students'])} students, new round '{a.round}' ==", flush=True)
    return tok


if __name__ == "__main__":
    try:
        tok = reuse() if a.reuse else setup()
        build(tok)
        run(tok)
    finally:
        report()
        T.save_state()
