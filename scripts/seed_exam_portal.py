#!/usr/bin/env python3
"""
Adds Campus Examination portal data on top of seed_demo.py (+ seed_student_portal.py): a leadership (CXO) account, the examination team (head,
coordinator, dean, two HODs, two teachers), sections A and B for every department and running batch, every student put in a section and semester,
subjects with their teachers, and three placement tests (two company tests with different proctoring, one practice test) so the student portal
has something to attend. Needs the backend in the dev profile (OTP / tokens returned) and the platform admin account.

  python3 scripts/seed_exam_portal.py [http://localhost:8080]

Safe to re-run: what exists is skipped.
"""
import json
import os
import sys
import uuid
import urllib.error
import urllib.request
from datetime import datetime, timedelta, timezone

sys.path.insert(0, os.path.dirname(__file__))
from seed_demo import BASE, TPO_EMAIL, TPO_PASS, ADMIN_EMAIL, ADMIN_PASS, call, ok, login, set_password  # noqa: E402

DOMAIN = "demo-college.edu.in"
EXAM_PASS = "Exam@1234"
CXO = (f"cxo@{DOMAIN}", "Cxo@12345", "Dr. Suresh Rao", "Principal")
HEAD = (f"exam.head@{DOMAIN}", "Dr. Meera Joshi", "Controller of Examinations")
STAFF = [  # email, name, role, designation, department codes
    (f"exam.coordinator@{DOMAIN}", "Rahul Deshpande", "EXAM_COORDINATOR", "Examination Coordinator", []),
    (f"exam.dean@{DOMAIN}", "Prof. Anita Kulkarni", "DEAN", "Dean, Academics", []),
    (f"hod.cse@{DOMAIN}", "Dr. Vikram Patil", "HOD", "HOD, Computer Science", ["CSE"]),
    (f"hod.it@{DOMAIN}", "Dr. Neha Sharma", "HOD", "HOD, Information Technology", ["IT"]),
    (f"teacher.cse@{DOMAIN}", "Prof. Sanjay Gupta", "TEACHER", "Assistant Professor", ["CSE"]),
    (f"teacher.it@{DOMAIN}", "Prof. Priya Nair", "TEACHER", "Assistant Professor", ["IT"]),
]
SUBJECTS = {  # department code -> (code, name, semester)
    "CSE": [("CS301", "Data Structures", 3), ("CS501", "Database Management Systems", 5), ("CS701", "Machine Learning", 7)],
    "IT": [("IT301", "Object Oriented Programming", 3), ("IT501", "Computer Networks", 5), ("IT701", "Cloud Computing", 7)],
}
COMMON = [("MA101", "Engineering Mathematics", 1), ("HS201", "Professional Communication", 2)]


def multipart(path, token, name, content):
    b = "----seed" + uuid.uuid4().hex
    data = (f'--{b}\r\nContent-Disposition: form-data; name="file"; filename="{name}"\r\nContent-Type: application/json\r\n\r\n').encode() + content + f"\r\n--{b}--\r\n".encode()
    req = urllib.request.Request(BASE + path, data=data, method="POST", headers={"Authorization": "Bearer " + token, "Content-Type": "multipart/form-data; boundary=" + b})
    try:
        with urllib.request.urlopen(req) as r:
            return r.status, json.loads(r.read() or b"null")
    except urllib.error.HTTPError as e:
        return e.code, json.loads(e.read() or b"null")


def mcq_test(title, minutes=30):
    return json.dumps({"title": title, "durationMinutes": minutes, "sections": [{"name": "Aptitude", "questions": [
        {"type": "MCQ", "text": "2 + 2 = ?", "options": ["3", "4", "5", "6"], "answer": 1},
        {"type": "MCQ", "text": "Which data structure works first in, first out?", "options": ["Stack", "Queue", "Tree", "Graph"], "answer": 1},
        {"type": "MCQ", "text": "SQL stands for?", "options": ["Structured Query Language", "Simple Query Logic", "Sequential Query Language", "Standard Quick List"], "answer": 0}]}]}).encode()


def main():
    admin = login(ADMIN_EMAIL, ADMIN_PASS)
    tpo = login(TPO_EMAIL, TPO_PASS)
    if not admin or not tpo:
        raise SystemExit("Run seed_demo.py first (platform admin and the demo TPO must be able to sign in).")
    college = ok(call("GET", "/api/v1/college/settings/profile", token=tpo), "college profile")["collegeId"]

    print("CXO (leadership) account ...")
    if not login(CXO[0], CXO[1]):
        ok(call("POST", "/api/v1/admin/cxo-users", {"collegeId": college, "fullName": CXO[2], "email": CXO[0], "designation": CXO[3], "password": CXO[1]}, admin), "cxo")

    print("Examination head ...")
    if not login(HEAD[0], EXAM_PASS):
        ok(call("POST", "/api/v1/admin/exam-users", {"collegeId": college, "fullName": HEAD[1], "email": HEAD[0], "designation": HEAD[2], "password": EXAM_PASS}, admin), "exam head")
    head = login(HEAD[0], EXAM_PASS)

    depts = {d["code"]: d for d in ok(call("GET", "/api/v1/exam/departments", token=head), "departments")}
    print("Staff ...")
    have = {s["email"] for s in ok(call("GET", "/api/v1/exam/staff", token=head), "staff")}
    for email, name, role, desig, codes in STAFF:
        if email in have:
            continue
        r = ok(call("POST", "/api/v1/exam/staff", {"fullName": name, "email": email, "role": role, "designation": desig,
                                                    "departmentIds": [depts[c]["id"] for c in codes if c in depts]}, head), "add " + email)
        set_password(email, EXAM_PASS)  # a known password instead of the temporary one

    print("Sections and students ...")
    students = []
    page = 0
    while True:
        p = ok(call("GET", f"/api/v1/exam/students?size=200&page={page}", token=head), "students")
        students += p["content"]
        if (page + 1) * 200 >= p["total"]:
            break
        page += 1
    running = [s for s in students if s["yearOfStudy"] > 0]
    groups = {}
    for s in running:
        groups.setdefault((s["branchId"], s["batchYear"]), []).append(s)
    for (branch, batch), members in groups.items():
        ok(call("POST", "/api/v1/exam/sections", {"branchId": branch, "batchYear": batch, "names": ["A", "B"]}, head), "sections")
    secs = ok(call("GET", "/api/v1/exam/sections", token=head), "sections list")
    by = {(s["branchId"], s["batchYear"], s["name"]): s["id"] for s in secs}
    mapped = 0
    for (branch, batch), members in groups.items():
        members.sort(key=lambda s: s["rollNumber"])
        for name, part in (("A", members[0::2]), ("B", members[1::2])):
            if not part:
                continue
            by_sem = {}
            for s in part:
                by_sem.setdefault(s["yearOfStudy"] * 2 - 1, []).append(s["id"])  # December: the odd semester of that year
            for sem, ids in by_sem.items():
                r = ok(call("POST", "/api/v1/exam/students/assign", {"studentIds": ids, "sectionId": by[(branch, batch, name)], "semester": sem}, head), "assign")
                mapped += r["updated"]
    print(f"  {mapped} students put in a section and semester")

    print("Subjects and teachers ...")
    teachers = {s["email"]: s["memberId"] for s in ok(call("GET", "/api/v1/exam/staff", token=head), "staff")}
    existing = {s["code"]: s for s in ok(call("GET", "/api/v1/exam/subjects", token=head), "subjects")}
    plan = [(code, name, sem, None, None) for code, name, sem in COMMON]
    for dept, items in SUBJECTS.items():
        if dept in depts:
            plan += [(code, name, sem, depts[dept]["id"], f"teacher.{dept.lower()}@{DOMAIN}") for code, name, sem in items]
    for code, name, sem, branch, teacher in plan:
        if code not in existing:
            ok(call("POST", "/api/v1/exam/subjects", {"code": code, "name": name, "branchId": branch, "semester": sem}, head), "subject " + code)
    for s in ok(call("GET", "/api/v1/exam/subjects", token=head), "subjects"):
        want = next((t for c, n, sem, b, t in plan if c == s["code"]), None)
        if want and want in teachers and not s["teachers"]:
            ok(call("PUT", f"/api/v1/exam/subjects/{s['id']}/teachers", {"memberIds": [teachers[want]]}, head), "teachers")

    print("Placement tests for the student portal ...")
    titles = {t["title"] for t in ok(call("GET", "/api/v1/college/prep/tests", token=tpo), "tests")}
    now = datetime.now(timezone.utc)
    iso = lambda d: d.strftime("%Y-%m-%dT%H:%M:%S.000Z")
    all_branches = [d["id"] for d in depts.values()]
    off = {"proctorCamera": False, "proctorVoice": False, "proctorScreen": False, "proctorFullscreen": False}
    specs = [
        ("TCS Aptitude Screening (light proctoring)", "EXAM", {**off, "proctorTabSwitch": True, "maxTabWarnings": 2}),
        ("Infosys Technical Round (strict proctoring)", "EXAM", {"proctorCamera": True, "proctorVoice": True, "proctorTabSwitch": True, "proctorScreen": True, "proctorFullscreen": True, "maxTabWarnings": 2, "maxAiWarnings": 4}),
        ("Aptitude Practice Drill", "PRACTICE", {}),
    ]
    for title, mode, rules in specs:
        if title in titles:
            continue
        t = ok(multipart("/api/v1/college/prep/tests", tpo, "t.json", mcq_test(title)), "upload " + title)
        body = {"mode": mode, "branchIds": all_branches if mode == "EXAM" else [], "batchYears": [], "shuffleQuestions": False, "shuffleOptions": False, "showAnswers": True,
                "resultsReleased": mode == "PRACTICE", **rules}
        if mode == "EXAM":
            body.update({"startsAt": iso(now - timedelta(minutes=5)), "endsAt": iso(now + timedelta(days=30))})
        ok(call("PUT", f"/api/v1/college/prep/tests/{t['id']}/settings", body, tpo), "settings " + title)
        ok(call("PATCH", f"/api/v1/college/prep/tests/{t['id']}/publish", {"published": True}, tpo), "publish " + title)

    print("\nDone. Examination portal accounts (/exam/login), password " + EXAM_PASS + ":")
    print(f"  Head        : {HEAD[0]}")
    for email, name, role, *_ in STAFF:
        print(f"  {role:<16}: {email}")
    print(f"  CXO         : {CXO[0]} / {CXO[1]}   (/cxo/login)")


if __name__ == "__main__":
    main()
