#!/usr/bin/env python3
"""
Scale test of the control-room board: a new college with 5 departments and N students (default 1000), one exam round with a paper per department,
and every student writing at once with a realistic mix (late starters, absent, leaving the test, camera flags on the strict paper, idle, auto-submit,
submits spread over the window). While they write, the board is measured (time and size, with and without cells) and checked against the database.

  python3 scripts/e2e_exam_scale_test.py [http://localhost:8092] [--students 1000] [--lead 6] [--window 20] [--duration 15] [--out DIR]

Writes DIR/state.json (the browser script reads it), DIR/report.md and DIR/timings.json.
"""
import argparse, heapq, json, os, random, statistics, sys, threading, time
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8092")
ap.add_argument("--students", type=int, default=1000)
ap.add_argument("--lead", type=float, default=6.0)
ap.add_argument("--window", type=int, default=20)
ap.add_argument("--duration", type=int, default=15)
ap.add_argument("--spread", type=int, default=840, help="students submit between 5 minutes and this many seconds after the start (a longer spread keeps the exam on for a manual look)")
ap.add_argument("--out", default=os.path.expanduser("~/proveyu-test-stack/live/scale"))
a = ap.parse_args()
sys.argv = [sys.argv[0], a.base, "--out", a.out]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import e2e_exam_live_test as T  # noqa: E402  (helpers: call, D, login, set_password, paper_json, chk, flaw, iso)

random.seed(7)
N = a.students
BR = [("CSE", "Computer Science & Engineering"), ("IT", "Information Technology"), ("ECE", "Electronics & Communication"), ("MECH", "Mechanical Engineering"), ("CIVIL", "Civil Engineering")]
STAMP = time.strftime("%m%d%H%M")
DOMAIN = f"sc{STAMP}.edu.in"
S = T.S
timings = []


def setup():
    print(f"== Setup: college, 5 departments, {N} students ==", flush=True)
    admin = T.login(*T.ADMIN)
    reg = T.D(T.call("POST", "/api/v1/college/auth/register", {"collegeName": f"Riverside Engineering College {STAMP}", "aicteCode": f"AICTE-SC-{STAMP}", "university": "University of Mumbai",
                                                                "city": "Nashik", "state": "Maharashtra", "emailDomain": DOMAIN, "website": f"https://{DOMAIN}", "tpoName": "Dr. Asha Menon",
                                                                "tpoPhone": "96" + str(int(time.time()))[-8:], "tpoEmail": f"tpo@{DOMAIN}", "password": "Demo@1234", "acceptTerms": True}), "register")
    T.D(T.call("POST", "/api/v1/auth/verify-email", {"token": reg["devVerificationToken"]}), "verify")
    tpo = T.login(f"tpo@{DOMAIN}", "Demo@1234")
    college = T.D(T.call("GET", "/api/v1/college/settings/profile", token=tpo), "profile")["collegeId"]
    branch = {c: T.D(T.call("POST", "/api/v1/college/settings/branches", {"code": c, "name": n}, tpo), "branch")["id"] for c, n in BR}
    year = time.localtime().tm_year + 1
    first = ["Aarav", "Vivaan", "Aditya", "Vihaan", "Arjun", "Sai", "Reyansh", "Ayaan", "Krishna", "Ishaan", "Ananya", "Diya", "Saanvi", "Aadhya", "Pari", "Anika", "Navya", "Myra", "Sara", "Ira",
             "Kabir", "Rohan", "Neha", "Pooja", "Siddharth", "Tara", "Meera", "Yash", "Dev", "Zoya", "Om", "Riya", "Kiran", "Nikhil", "Isha", "Varun", "Tanvi", "Harsh", "Mihir", "Anaya"]
    last = ["Sharma", "Patil", "Iyer", "Reddy", "Gupta", "Khan", "Joshi", "Menon", "Das", "Nair", "Kulkarni", "Singh", "Rao", "Shah", "Pawar", "Bose", "Verma", "Ghosh"]
    base_phone = int(time.time()) % 10000

    def make(i):
        c = BR[i % 5][0]; j = i // 5
        fn, ln = first[i % len(first)], last[(i * 7 + i // 40) % len(last)]
        st = T.D(T.call("POST", "/api/v1/college/students", {"rollNumber": f"{year % 100}{c}{j + 1:04d}", "firstName": fn, "lastName": ln, "email": f"s{i:04d}.{c.lower()}@{DOMAIN}",
                                                             "phone": f"9{base_phone:04d}{i:05d}", "gender": "Female" if i % 2 else "Male", "branchId": branch[c], "batchYear": year,
                                                             "degree": "B.Tech", "cgpa": 7.5, "tenthPercent": 80, "twelfthPercent": 75, "activeBacklogs": 0, "gapYears": 0, "skills": ["Java"]}, tpo), f"student {i}")
        T.set_password(st["email"], T.PASS_STUDENT)
        return {"i": i, "branch": c, "email": st["email"], "name": f"{fn} {ln}", "id": st["id"]}
    t0 = time.time()
    with ThreadPoolExecutor(24) as ex:
        students = list(ex.map(make, range(N)))
    print(f"   {N} students in {time.time() - t0:.0f}s", flush=True)
    T.D(T.call("POST", "/api/v1/admin/exam-users", {"collegeId": college, "fullName": "Dr. Ravi Kulkarni", "email": f"exam.head@{DOMAIN}", "designation": "Controller of Examinations", "password": T.PASS_STAFF}, admin), "head")
    head = T.login(f"exam.head@{DOMAIN}", T.PASS_STAFF)
    depts = {d["code"]: d["id"] for d in T.D(T.call("GET", "/api/v1/exam/departments", token=head), "departments")}
    staff = [(f"exam.coordinator@{DOMAIN}", "Sneha Patil", "EXAM_COORDINATOR", []), (f"exam.dean@{DOMAIN}", "Prof. Arun Shah", "DEAN", [])]
    for c, _ in BR:
        staff += [(f"hod.{c.lower()}@{DOMAIN}", f"Dr. HOD {c}", "HOD", [c]), (f"teacher.{c.lower()}@{DOMAIN}", f"Prof. Teacher {c}", "TEACHER", [c])]
    for email, name, role, codes in staff:
        T.D(T.call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": role.title(), "departmentIds": [depts[x] for x in codes]}, head), "staff")
        T.set_password(email, T.PASS_STAFF)
    tok = {e: T.login(e, T.PASS_STAFF) for e, *_ in staff}
    tok["head"] = head
    for c, _ in BR:
        T.D(T.call("POST", "/api/v1/exam/sections", {"branchId": depts[c], "batchYear": year, "names": ["A"]}, head), "sections")
    secs = {x["branchCode"]: x["id"] for x in T.D(T.call("GET", "/api/v1/exam/sections", token=head), "sections")}
    for c, _ in BR:
        ids = [s["id"] for s in students if s["branch"] == c]
        for k in range(0, len(ids), 200):
            T.D(T.call("POST", "/api/v1/exam/students/assign", {"studentIds": ids[k:k + 200], "sectionId": secs[c], "semester": 7}, head), "assign")
    subj = {}
    for c, _ in BR:
        code, name = T.SUBJECT[c]
        T.D(T.call("POST", "/api/v1/exam/subjects", {"code": code, "name": name, "branchId": depts[c], "semester": 7, "elective": False}, head), "subject")
    for x in T.D(T.call("GET", "/api/v1/exam/subjects", token=head), "subjects"):
        c = next((k for k, v in T.SUBJECT.items() if v[0] == x["code"]), None)
        if c:
            subj[c] = x["id"]
            T.D(T.call("PUT", f"/api/v1/exam/subjects/{x['id']}/teachers", {"memberIds": [next(s["memberId"] for s in T.D(T.call("GET", "/api/v1/exam/staff", token=head), "staff") if s["email"] == f"teacher.{c.lower()}@{DOMAIN}")]}, head), "teacher")
    S.update(domain=DOMAIN, collegeId=college, staffPass=T.PASS_STAFF, studentPass=T.PASS_STUDENT, year=year, depts=depts, subjects=subj, students=students)
    return tok


def build(tok):
    print("== Exam round: 5 papers ==", flush=True)
    head, coord = tok["head"], tok[f"exam.coordinator@{DOMAIN}"]
    cid = T.D(T.call("POST", "/api/v1/exam/cycles", {"name": f"Sessional 1 - {N} students", "kind": "SESSIONAL_1", "academicYear": "2026-27"}, head), "cycle")["id"]
    start = datetime.now(timezone.utc) + timedelta(minutes=a.lead)
    end = start + timedelta(minutes=a.window)
    papers = {}
    for c, _ in BR:
        pr = T.PROCTOR[c]
        body = {"subjectId": S["subjects"][c], "startsAt": T.iso(start), "endsAt": T.iso(end), "audience": [{"branchId": S["depts"][c], "batchYear": S["year"], "sectionIds": []}],
                "proctoring": {"camera": pr[0], "voice": pr[1], "tabSwitch": pr[2], "screen": pr[3], "fullscreen": pr[4], "maxTabWarnings": pr[5], "maxAiWarnings": pr[6]}}
        papers[c] = T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, head), "paper")["id"]
        T.D(T.call("POST", f"/api/v1/exam/papers/{papers[c]}/upload", token=tok[f"teacher.{c.lower()}@{DOMAIN}"], files={"file": (c + ".json", T.paper_json(T.SUBJECT[c][1] + " Sessional 1", a.duration), "application/json")}), "upload")
        T.D(T.call("POST", f"/api/v1/exam/papers/{papers[c]}/approve", token=coord), "approve")
    T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=coord), "publish")
    det = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}", token=head), "detail")
    T.chk(f"5 papers published, {N} students in total", sum(p["students"] for p in det["papers"]) == N, [p["students"] for p in det["papers"]])
    S.update(cycleId=cid, startsAt=T.iso(start), endsAt=T.iso(end), papers=papers, testIds={p["subjectCode"]: p["testId"] for p in det["papers"]})
    T.save_state()


# ------------------------------------------------------------------ the exam: a timeline of actions, run by a pool as they fall due
def plan():
    """Per student: (seconds after start, action, args). Mix: 6% absent, 4% idle (start, never save again, timer closes), 12% leave the test once,
    4% three times (auto-submit where it is on), 15% of CSE camera events, submits spread between 5 and 14 minutes."""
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
    tid = S["testIds"][T.SUBJECT[s["branch"]][0]]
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
    except Exception as e:  # never stop the timeline
        s["err"] = repr(e)[:120]


def measure(tag, token, cells=True):
    t0 = time.time()
    r = T.call("GET", f"/api/v1/exam/live/board?cells={'true' if cells else 'false'}", token=token, raw=True)
    ms = (time.time() - t0) * 1000
    timings.append({"tag": tag, "cells": cells, "ms": round(ms), "bytes": len(r[1]) if r[0] == 200 else 0, "status": r[0], "at": datetime.now(timezone.utc).isoformat()})
    return json.loads(r[1])["data"] if r[0] == 200 else None


def truth():
    """What the database says right now, for the students of this round."""
    tests = ",".join("'" + x + "'" for x in S["testIds"].values())
    import subprocess
    q = f"select sum(submitted_at is null and deadline_at > now()), sum(submitted_at is not null), count(*) from prep_attempts where test_id in ({tests})"
    out = subprocess.run(["mysql", "-h127.0.0.1", "-P33308", "-uptest", "PROVEYU", "-N", "-e", q], capture_output=True, text=True, env={**os.environ, "MYSQL_PWD": "ptest"}).stdout.split()
    return [int(x) if x != "NULL" else 0 for x in out]


def run(tok):
    head = tok["head"]
    hod = tok[f"hod.cse@{DOMAIN}"]
    print("== Signing in the students ==", flush=True)
    with ThreadPoolExecutor(24) as ex:
        for s, t in zip(S["students"], ex.map(lambda s: T.login(s["email"], T.PASS_STUDENT), S["students"])):
            s["token"] = t
    T.chk(f"all {N} students signed in", all(s["token"] for s in S["students"]))
    T.save_state()
    jobs = plan()
    print(f"   {len(jobs)} actions planned; absent {sum(1 for s in S['students'] if s['plan'] == 'ABSENT')}, idle {sum(1 for s in S['students'] if s['plan'] == 'IDLE')}", flush=True)
    T.wait_until(S["startsAt"], "exam start")
    t0 = time.time()
    pool = ThreadPoolExecutor(40)
    i = 0
    next_measure = 0
    while i < len(jobs) or time.time() - t0 < a.window * 60 + 60:
        now = time.time() - t0
        while i < len(jobs) and jobs[i][0] <= now:
            pool.submit(act, jobs[i]); i += 1
        if now >= next_measure:
            b = measure("head", head, True); measure("head", head, False); hb = measure("hod_cse", hod, True)
            if b:
                print(f"   t+{now:4.0f}s board: writing {b['writing']} idle {b['idle']} submitted {b['submitted']} not started {b['notStarted']} flagged {b['flagged']} high {b['high']}  "
                      f"[{timings[-3]['ms']} ms, {timings[-3]['bytes'] // 1024} KB with cells; {timings[-2]['ms']} ms summary]", flush=True)
            if 200 < now < 260 and not S.get("checkedMid"):
                S["checkedMid"] = True
                time.sleep(5)  # past the 4 s cache
                b = measure("head", head, True)
                db = truth()
                T.chk("board total = all students of the round", b["total"] == N, b["total"])
                T.chk("board writing + idle + time up matches the open attempts in the database (±3 for actions in flight)", abs((b["writing"] + b["idle"]) - db[0]) <= 3, (b["writing"] + b["idle"], db[0]))
                T.chk("board submitted matches the database (±3)", abs(b["submitted"] - db[1]) <= 3, (b["submitted"], db[1]))
                T.chk("board cells: one per student", len(b["cells"]) == N, len(b["cells"]))
                hb = measure("hod_cse", hod, True)
                T.chk("HOD CSE: only CSE (1 department, a fifth of the students)", len(hb["depts"]) == 1 and hb["depts"][0]["code"] == "CSE" and hb["total"] == N // 5, (hb["total"], [d["code"] for d in hb["depts"]]))
                te = T.call("GET", "/api/v1/exam/live/board", token=tok[f"teacher.cse@{DOMAIN}"])
                T.chk("teacher refused (403)", te[0] == 403, te[0])
                st = T.call("GET", "/api/v1/exam/live/board", token=S["students"][0]["token"])
                T.chk("student refused", st[0] in (401, 403), st[0])
            next_measure = now + 20
        time.sleep(0.2)
    pool.shutdown(wait=True)
    errs = [s for s in S["students"] if s.get("err")]
    T.chk("no student action failed", not errs, [(s["email"], s["err"]) for s in errs[:5]])
    time.sleep(70)  # let the timer sweeper close the idle ones
    b = measure("head", head, True)
    T.chk("after the window and the sweeper: nobody writing or idle", b["writing"] + b["idle"] == 0, (b["writing"], b["idle"]))
    absent = sum(1 for s in S["students"] if s["plan"] == "ABSENT")
    T.chk("not started on the board = the absent students", b["notStarted"] == absent, (b["notStarted"], absent))


def report():
    ms_cells = [t["ms"] for t in timings if t["tag"] == "head" and t["cells"]]
    ms_sum = [t["ms"] for t in timings if t["tag"] == "head" and not t["cells"]]
    kb = [t["bytes"] / 1024 for t in timings if t["tag"] == "head" and t["cells"]]
    q = lambda v, p: sorted(v)[min(len(v) - 1, int(len(v) * p))] if v else 0
    json.dump(timings, open(os.path.join(a.out, "timings.json"), "w"), indent=1)
    lines = [f"# Control-room board: {N} students", "",
             f"Board with cells: median {statistics.median(ms_cells):.0f} ms, p95 {q(ms_cells, .95)} ms, max {max(ms_cells)} ms, size {statistics.median(kb):.0f} KB (uncompressed)" if ms_cells else "",
             f"Summary only: median {statistics.median(ms_sum):.0f} ms, p95 {q(ms_sum, .95)} ms" if ms_sum else "", ""]
    open(os.path.join(a.out, "timing.md"), "w").write("\n".join(lines))
    print("\n".join(lines))
    T.write_report()


if __name__ == "__main__":
    try:
        tok = setup()
        build(tok)
        run(tok)
    finally:
        report()
        T.save_state()
