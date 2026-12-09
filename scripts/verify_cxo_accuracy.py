#!/usr/bin/env python3
"""
Checks every number the CXO portal can show against the database, for one college.

For every metric in the catalog and every dimension it allows, the CXO API (/api/v1/cxo/dashboards/run) is asked for the data and
the same number is computed here independently: raw rows are read from the tables with plain SELECTs and counted / averaged in
Python (none of the portal's SQL is reused). Read-only: nothing is written to the database.

  BASE=http://localhost:8080 DB_NAME=proveyufinaldb DB_USER=... DB_PASS=... [DB_HOST=127.0.0.1 DB_PORT=3306] CXO_EMAIL=... CXO_PASSWORD=... \
    python3 scripts/verify_cxo_accuracy.py
"""
import json
import os
import subprocess
import sys
import urllib.request
from collections import defaultdict
from datetime import date, datetime, timedelta

BASE = os.environ.get("BASE", "http://localhost:8080")
DB = os.environ["DB_NAME"]
TOL = 0.06
COMPLETE = {"BRANCH", "TOPIC", "DIFFICULTY", "GENDER", "CGPA_BAND", "LANGUAGE", "TYPE", "STATUS", "TIER", "CTC_BAND", "ROUND", "STAGE", "BACKLOG", "TENTH_BAND", "TWELFTH_BAND",
            "CYCLE", "LAB", "SECTION", "SEMESTER", "ROLE", "PROGRAMME",
            "DEGREE", "GAP", "MODE", "SOURCE", "REASON", "READINESS", "ACTION", "SCORE_BAND", "PROCTOR", "ENGAGEMENT"}
ACTIVE = {"OFFERED", "ACCEPTED", "JOINED"}
PLACED = {"ACCEPTED", "JOINED"}


def call(method, path, body=None, token=None):
    req = urllib.request.Request(BASE + path, method=method, data=None if body is None else json.dumps(body).encode())
    req.add_header("Content-Type", "application/json")
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())


def rows(sql):
    env = dict(os.environ, MYSQL_PWD=os.environ.get("DB_PASS", ""))
    out = subprocess.run(["mysql", "-h" + os.environ.get("DB_HOST", "127.0.0.1"), "-P" + os.environ.get("DB_PORT", "3306"), "-u" + os.environ.get("DB_USER", "root"), "-B", "--raw", DB, "-e", sql],
                         capture_output=True, text=True, env=env, check=True).stdout.splitlines()
    if not out:
        return []
    head = out[0].split("\t")
    return [{k: (None if v == "NULL" else v) for k, v in zip(head, line.split("\t"))} for line in out[1:]]


def num(v):
    return None if v is None else float(v)


def month(v):
    return v[:7] if v else None


def ist_month(v):
    """A UTC datetime as the month in India (the portal counts Code ground days in IST)."""
    return (datetime.strptime(v[:19], "%Y-%m-%d %H:%M:%S") + timedelta(minutes=330)).strftime("%Y-%m") if v else None


def gender(g):
    """Gender as the portal reads it, however the college typed it ("M", "male", "F", "Female" ...)."""
    u = (g or "").strip().upper()
    return "Male" if u in ("M", "MALE", "BOY", "MAN") else "Female" if u in ("F", "FEMALE", "GIRL", "WOMAN") else "Not given" if not u else "Other"


def level(d):
    return {"EASY": "Easy", "MEDIUM": "Medium", "HARD": "Hard"}.get((d or "").strip().upper(), "Unknown")


def cgpa_band(c):
    if c is None:
        return "No CGPA"
    c = float(c)
    return "Below 6" if c < 6 else "6-7" if c < 7 else "7-8" if c < 8 else "8-9" if c < 9 else "9 and above"


def backlog(s):
    b = s.get("active_backlogs")
    return "Not given" if b is None else "With backlogs" if int(b) > 0 else "No backlogs"


def pband(v):
    if v is None:
        return "Not given"
    v = float(v)
    return "Below 60%" if v < 60 else "60-70%" if v < 70 else "70-80%" if v < 80 else "80-90%" if v < 90 else "90% and above"


def rnd(x, d):
    return None if x is None else round(x + 1e-9, d)


def main():
    me = call("POST", "/api/v1/auth/login", {"email": os.environ["CXO_EMAIL"], "password": os.environ["CXO_PASSWORD"]})["data"]
    tok = me["token"]
    C = me["collegeId"]
    print(f"College: {me['collegeName']} ({C})\n")
    catalog = call("GET", "/api/v1/cxo/catalog", token=tok)["data"]

    # ---------------- raw data (plain SELECTs only)
    branches = {r["id"]: r["code"] for r in rows(f"select id, code from college_branches where college_id='{C}'")}
    students = rows(f"select id, user_id, branch_id, batch_year, status, first_name, last_name, roll_number, cgpa, gender, active_backlogs, tenth_percent, twelfth_percent, degree, gap_years, linkedin_url, github_url from college_students "
                    f"where college_id='{C}' and deleted_at is null")
    st = {s["id"]: s for s in students}
    by_user = {s["user_id"]: s for s in students if s["user_id"]}
    companies = {r["id"]: r for r in rows(f"select id, name, mou_status, deleted_at, industry, hq_location, created_at, mou_expiry, next_follow_up from college_companies where college_id='{C}'")}
    tiers = {r["tier_rank"]: r["name"] for r in rows(f"select tier_rank, name from college_tiers where college_id='{C}'")}
    offers = [o for o in rows(f"select student_id, company_id, drive_id, ctc_lpa, tier_rank, offer_date, status from college_offers where college_id='{C}'")
              if o["student_id"] in st]
    drives = rows(f"select id, company_id, ctc_lpa, drive_type, drive_date, status from college_drives where college_id='{C}' and deleted_at is null")
    all_drives = {r["id"]: r for r in rows(f"select id, company_id, drive_type, title from college_drives where college_id='{C}'")}
    apps = [a for a in rows(f"select id, student_id, drive_id, status, created_at, source from college_applications where college_id='{C}'") if a["student_id"] in st]
    app_by_id = {a["id"]: a for a in apps}
    rounds = {r["id"]: r for r in rows(f"select id, drive_id, seq, round_type, scheduled_at from college_drive_rounds where college_id='{C}'")}
    results = [x for x in rows(f"select round_id, application_id, result from college_round_results where college_id='{C}'")
               if x["application_id"] in app_by_id and x["round_id"] in rounds]
    anns = {a["id"]: a for a in rows(f"select id, title, created_at from college_announcements where college_id='{C}'")}
    recips = [r for r in rows(f"select announcement_id, student_id, read_at from college_announcement_recipients where college_id='{C}'")
              if r["student_id"] in st and r["announcement_id"] in anns]
    ocjobs = {j["id"]: j for j in rows("select id, company_name, role_title, job_type, work_mode from off_campus_jobs")}
    slots = rows(f"select drive_id, status, starts_at, reschedule_count, reminder_sent_at, meeting_link, room, panel_name from college_interview_slots where college_id='{C}'")
    tests = {r["id"]: r["title"] for r in rows("select id, title from prep_tests")}
    attempts = [a for a in rows("select user_id, test_id, score, max_score, submitted_at from prep_attempts where submitted_at is not null")
                if a["user_id"] in by_user]
    sessions = [x for x in rows(f"select id, student_id, interview_type, difficulty, status, started_at, credit_source from ai_interview_sessions where college_id='{C}'")
                if x["student_id"] in st]
    reports = {r["session_id"]: num(r["overall_score"]) for r in rows("select session_id, overall_score from ai_interview_reports")}
    all_attempts = {a["id"]: a for a in rows("select id, user_id, test_id from prep_attempts") if a["user_id"] in by_user}
    events = [e for e in rows("select attempt_id, kind, occurred_at from prep_proctor_events") if e["attempt_id"] in all_attempts]
    offcampus = [o for o in rows(f"select student_id, job_id, status, applied_at from off_campus_applications where college_id='{C}' and applied_at is not null")
                 if o["student_id"] in st]

    # Code ground: submissions and progress of this college's students; topic and level from the problem bank
    topic_title = {r["topic_key"]: r["title"] for r in rows("select topic_key, title from code_ground_topics")}
    bank = {r["problem_key"]: r for r in rows("select problem_key, topic_key, json_unquote(json_extract(spec, '$.difficulty')) as difficulty "
                                               "from code_ground_problems")}
    subs = [x for x in rows("select user_id, problem_key, language, verdict, created_at from code_ground_submissions") if x["user_id"] in by_user]
    progress = [x for x in rows("select user_id, item_type, item_key, done_at from code_ground_progress where done_at is not null") if x["user_id"] in by_user]

    def br(s):
        return branches.get(s["branch_id"]) or "Unknown"

    eligible = [s for s in students if s["status"] not in ("DEBARRED", "OPTED_OUT")]
    placed_ids = {o["student_id"] for o in offers if o["status"] in PLACED}
    active = [o for o in offers if o["status"] in ACTIVE]
    today = date.today()
    window = []  # last 12 months, as the portal shows a month chart
    y, m = today.year, today.month
    for _ in range(12):
        window.insert(0, f"{y:04d}-{m:02d}")
        m -= 1
        if m == 0:
            y, m = y - 1, 12

    def comp(cid):
        return (companies.get(cid) or {}).get("name") or "Unknown"

    def drive_comp(did):
        return comp((all_drives.get(did) or {}).get("company_id"))

    def tier(o):
        return tiers.get(o["tier_rank"]) or "Unknown"

    def band(c):
        return "Below 3 LPA" if c < 3 else "3-5 LPA" if c < 5 else "5-8 LPA" if c < 8 else "8-12 LPA" if c < 12 else "12-20 LPA" if c < 20 else "20+ LPA"

    # (items, label function per dimension, month function, aggregate) per metric
    def count(xs):
        return float(len(xs))

    def avg_of(f, d):
        return lambda xs: rnd(sum(f(x) for x in xs) / len(xs), d) if xs else None

    def rate(xs, ok):
        return rnd(100.0 * sum(1 for x in xs if ok(x)) / len(xs), 1) if xs else None

    sdims = {"BRANCH": br, "BATCH": lambda s: s["batch_year"] or "Unknown", "GENDER": lambda s: gender(s["gender"]),
             "CGPA_BAND": lambda s: cgpa_band(s["cgpa"]), "BACKLOG": backlog, "TENTH_BAND": lambda s: pband(s["tenth_percent"]),
             "TWELFTH_BAND": lambda s: pband(s["twelfth_percent"])}

    def offer_type(o):  # the type of the drive the offer came from; DIRECT when it was recorded without one
        return (all_drives.get(o["drive_id"]) or {}).get("drive_type") or "DIRECT" if o.get("drive_id") else "DIRECT"
    odims = {"COMPANY": lambda o: comp(o["company_id"]), "BRANCH": lambda o: br(st[o["student_id"]]),
             "BATCH": lambda o: st[o["student_id"]]["batch_year"] or "Unknown", "TIER": tier, "STATUS": lambda o: o["status"],
             "GENDER": lambda o: gender(st[o["student_id"]]["gender"]), "CGPA_BAND": lambda o: cgpa_band(st[o["student_id"]]["cgpa"]),
             "TYPE": offer_type, "BACKLOG": lambda o: backlog(st[o["student_id"]])}
    adims = {"STATUS": lambda a: a["status"], "COMPANY": lambda a: drive_comp(a["drive_id"]), "BRANCH": lambda a: br(st[a["student_id"]]),
             "TYPE": lambda a: (all_drives.get(a["drive_id"]) or {}).get("drive_type") or "Unknown",
             "BATCH": lambda a: st[a["student_id"]]["batch_year"] or "Unknown"}
    tdims = {"TEST": lambda a: tests.get(a["test_id"]) or "Unknown", "BRANCH": lambda a: br(by_user[a["user_id"]]),
             "BATCH": lambda a: by_user[a["user_id"]]["batch_year"] or "Unknown"}
    xdims = {"TYPE": lambda x: x["interview_type"], "DIFFICULTY": lambda x: level(x["difficulty"]), "BRANCH": lambda x: br(st[x["student_id"]]),
             "BATCH": lambda x: st[x["student_id"]]["batch_year"] or "Unknown"}
    with_ctc = [o for o in active if o["ctc_lpa"] is not None]
    scored = [a for a in attempts if a["score"] is not None and num(a["max_score"]) and num(a["max_score"]) > 0]
    reported = [x for x in sessions if x["id"] in reports and reports[x["id"]] is not None]
    decided = [a for a in apps if a["status"] in ("SELECTED", "REJECTED")]

    def name(s):
        n = f"{s['first_name'] or ''} {s['last_name'] or ''}".strip()
        return f"{n} ({s['roll_number'] or '-'}) · {branches.get(s['branch_id']) or '-'} · {s['batch_year'] or '-'}"

    def rnd_student(x):
        return st[app_by_id[x["application_id"]]["student_id"]]

    def job(o):
        j = ocjobs.get(o["job_id"])
        return f"{j['role_title']} · {j['company_name']}" if j and j["role_title"] is not None and j["company_name"] is not None else "Unknown"

    rdims = {"ROUND": lambda x: rounds[x["round_id"]]["round_type"], "COMPANY": lambda x: drive_comp(rounds[x["round_id"]]["drive_id"]),
             "BRANCH": lambda x: br(rnd_student(x)), "BATCH": lambda x: rnd_student(x)["batch_year"] or "Unknown"}
    rmonth = lambda x: month(rounds[x["round_id"]]["scheduled_at"])
    pdims = {"TYPE": lambda e: e["kind"], "TEST": lambda e: tests.get(all_attempts[e["attempt_id"]]["test_id"]) or "Unknown",
             "BRANCH": lambda e: br(by_user[all_attempts[e["attempt_id"]]["user_id"]]),
             "BATCH": lambda e: by_user[all_attempts[e["attempt_id"]]["user_id"]]["batch_year"] or "Unknown"}
    andims = {"ANNOUNCEMENT": lambda r: anns[r["announcement_id"]]["title"], "BRANCH": lambda r: br(st[r["student_id"]]),
              "BATCH": lambda r: st[r["student_id"]]["batch_year"] or "Unknown"}

    def plevel(key):
        return level((bank.get(key) or {}).get("difficulty"))

    def topic_of(key):
        return topic_title.get((bank.get(key) or {}).get("topic_key")) or "Unknown"

    cu = lambda x: by_user[x["user_id"]]
    cdims = {"LANGUAGE": lambda x: x["language"], "TOPIC": lambda x: topic_of(x["problem_key"]), "DIFFICULTY": lambda x: plevel(x["problem_key"]),
             "BRANCH": lambda x: br(cu(x)), "BATCH": lambda x: cu(x)["batch_year"] or "Unknown", "GENDER": lambda x: gender(cu(x)["gender"])}
    solved = [x for x in progress if x["item_type"] == "PROBLEM"]
    guides = [x for x in progress if x["item_type"] == "GUIDE"]
    gdims = {"TOPIC": lambda x: topic_title.get(x["item_key"]) or "Unknown", "BRANCH": lambda x: br(cu(x)),
             "BATCH": lambda x: cu(x)["batch_year"] or "Unknown"}

    M = {
        "code_submissions": (subs, {**cdims, "STATUS": lambda x: x["verdict"]}, lambda x: ist_month(x["created_at"]), count),
        "code_accept_rate": (subs, cdims, lambda x: ist_month(x["created_at"]), lambda xs: rate(xs, lambda x: x["verdict"] == "ACCEPTED")),
        "code_active_coders": (subs, {k: v for k, v in cdims.items() if k not in ("TOPIC", "DIFFICULTY")}, lambda x: ist_month(x["created_at"]),
                               lambda xs: float(len({x["user_id"] for x in xs}))),
        "code_problems_solved": (solved, {"TOPIC": lambda x: topic_of(x["item_key"]), "DIFFICULTY": lambda x: plevel(x["item_key"]),
                                          "BRANCH": lambda x: br(cu(x)), "BATCH": lambda x: cu(x)["batch_year"] or "Unknown",
                                          "GENDER": lambda x: gender(cu(x)["gender"]), "STUDENT": lambda x: name(cu(x))},
                                 lambda x: ist_month(x["done_at"]), count),
        "code_guides_read": (guides, gdims, lambda x: ist_month(x["done_at"]), count),
        "code_guide_readers": (guides, gdims, lambda x: ist_month(x["done_at"]), lambda xs: float(len({x["user_id"] for x in xs}))),
        "offer_decisions": (offers, odims, lambda o: month(o["offer_date"]), count),
        "offer_acceptance_rate": ([o for o in offers if o["status"] in ("ACCEPTED", "JOINED", "DECLINED")],
                                  {k: v for k, v in odims.items() if k != "STATUS"}, lambda o: month(o["offer_date"]),
                                  lambda xs: rate(xs, lambda o: o["status"] in PLACED)),
        "unplaced_list": ([s for s in eligible if s["id"] not in placed_ids], {"STUDENT": name}, None,
                          lambda xs: max((num(x["cgpa"]) for x in xs if x["cgpa"] is not None), default=None)),
        "round_results": (results, {**rdims, "STATUS": lambda x: x["result"]}, rmonth, count),
        "round_pass_rate": ([x for x in results if x["result"] in ("PASS", "FAIL")], rdims, rmonth, lambda xs: rate(xs, lambda x: x["result"] == "PASS")),
        "announcements": (list(anns.values()), {}, lambda a: month(a["created_at"]), count),
        "announcement_read_rate": (recips, andims, lambda r: month(anns[r["announcement_id"]]["created_at"]),
                                   lambda xs: rate(xs, lambda r: r["read_at"] is not None)),
        "proctoring_flags": (events, pdims, lambda e: month(e["occurred_at"]), count),
        "flagged_attempts": (events, {k: v for k, v in pdims.items() if k != "TYPE"}, lambda e: month(e["occurred_at"]),
                             lambda xs: float(len({e["attempt_id"] for e in xs}))),
        "students_total": (students, {**sdims, "STATUS": lambda s: s["status"]}, None, count),
        "placed_students": ([s for s in students if s["id"] in placed_ids], sdims, None, count),
        "placement_rate": (eligible, sdims, None, lambda xs: rate(xs, lambda s: s["id"] in placed_ids)),
        "unplaced_students": ([s for s in eligible if s["id"] not in placed_ids], sdims, None, count),
        "offers": (active, odims, lambda o: month(o["offer_date"]), count),
        "avg_ctc": (with_ctc, {k: v for k, v in odims.items() if k != "STATUS"}, lambda o: month(o["offer_date"]), avg_of(lambda o: num(o["ctc_lpa"]), 2)),
        "highest_ctc": (with_ctc, {k: v for k, v in odims.items() if k != "STATUS"}, lambda o: month(o["offer_date"]),
                        lambda xs: max(num(o["ctc_lpa"]) for o in xs) if xs else None),
        "offers_by_ctc": (with_ctc, {"CTC_BAND": lambda o: band(num(o["ctc_lpa"]))}, lambda o: month(o["offer_date"]), count),
        "drives": (drives, {"STATUS": lambda d: d["status"], "TYPE": lambda d: d["drive_type"], "COMPANY": lambda d: comp(d["company_id"])},
                   lambda d: month(d["drive_date"]), count),
        "avg_drive_ctc": ([d for d in drives if d["ctc_lpa"] is not None], {"TYPE": lambda d: d["drive_type"], "COMPANY": lambda d: comp(d["company_id"])},
                          lambda d: month(d["drive_date"]), avg_of(lambda d: num(d["ctc_lpa"]), 2)),
        "applications": (apps, adims, lambda a: month(a["created_at"]), count),
        "selection_rate": (decided, {k: v for k, v in adims.items() if k != "STATUS"}, lambda a: month(a["created_at"]),
                           lambda xs: rate(xs, lambda a: a["status"] == "SELECTED")),
        "interviews": (slots, {"STATUS": lambda i: i["status"], "COMPANY": lambda i: drive_comp(i["drive_id"])}, lambda i: month(i["starts_at"]), count),
        "companies": ([c for c in companies.values() if c["deleted_at"] is None], {"STATUS": lambda c: c["mou_status"]}, None, count),
        "mock_test_attempts": (attempts, tdims, lambda a: month(a["submitted_at"]), count),
        "mock_test_avg_score": (scored, tdims, lambda a: month(a["submitted_at"]), avg_of(lambda a: 100 * num(a["score"]) / num(a["max_score"]), 1)),
        "ai_interviews": (sessions, {**xdims, "STATUS": lambda x: x["status"]}, lambda x: month(x["started_at"]), count),
        "ai_interview_score": (reported, xdims, lambda x: month(x["started_at"]), avg_of(lambda x: reports[x["id"]], 1)),
        "offcampus_applications": (offcampus, {"STATUS": lambda o: o["status"], "BRANCH": lambda o: br(st[o["student_id"]]),
                                               "BATCH": lambda o: st[o["student_id"]]["batch_year"] or "Unknown",
                                               "COMPANY": lambda o: (ocjobs.get(o["job_id"]) or {}).get("company_name") or "Unknown", "JOB": job},
                                   lambda o: month(o["applied_at"]), count),
    }


    # ---------------- campus examination portal (V56-V63): plain SELECTs, counted here (none of the portal's SQL is reused)
    dbnow = rows("select now() as n")[0]["n"]
    cycles = {r["id"]: r for r in rows(f"select id, name, kind, academic_year, status, created_at from campus_exam_cycles where college_id='{C}'")}
    subjects = {r["id"]: r for r in rows(f"select id, code, name, branch_id, semester, elective, active from campus_exam_subjects where college_id='{C}'")}
    papers = {r["id"]: r for r in rows(f"select id, cycle_id, subject_id, test_id, starts_at, ends_at, status, marks_locked_at, seats_sent_at, reminded_day_at, reminded_soon_at, "
                                       f"proctor_camera, proctor_voice, proctor_tab_switch, proctor_screen, proctor_fullscreen, uploaded_at, approved_at "
                                       f"from campus_exam_papers where college_id='{C}'") if r["cycle_id"] in cycles and r["subject_id"] in subjects}
    paper_by_test = {p["test_id"]: p for p in papers.values() if p["test_id"]}
    members = {r["id"]: r for r in rows(f"select id, role, status from campus_exam_members where college_id='{C}'")}
    labs = {r["id"]: r for r in rows(f"select id, name, capacity from campus_exam_labs where college_id='{C}'")}
    ex_ps = [r for r in rows("select paper_id, student_id from campus_exam_paper_students") if r["paper_id"] in papers and r["student_id"] in st]
    ex_rc = [r for r in rows("select paper_id, student_id, status from campus_exam_rollcall") if r["paper_id"] in papers and r["student_id"] in st]
    all_seats = [r for r in rows("select paper_id, student_id, lab_id from campus_exam_seats") if r["paper_id"] in papers]
    seated_papers = {r["paper_id"] for r in all_seats}
    ex_seats = [r for r in all_seats if r["student_id"] in st and r["lab_id"] in labs]
    duties = [r for r in rows(f"select lab_id, member_id, starts_at, ends_at from campus_exam_duties where college_id='{C}'") if r["lab_id"] in labs and r["member_id"] in members]
    notices = {r["id"]: r for r in rows(f"select id, title, scope, created_at from campus_exam_notices where college_id='{C}'")}
    notice_rcp = [r for r in rows("select notice_id, student_id, read_at from campus_exam_notice_recipients") if r["notice_id"] in notices and r["student_id"] in st]
    messages = {r["id"]: r for r in rows(f"select id, kind, created_at from campus_exam_messages where college_id='{C}'")}
    message_rcp = [r for r in rows("select message_id, read_at from campus_exam_message_recipients") if r["message_id"] in messages]
    sections = {r["id"]: r for r in rows(f"select id, branch_id, batch_year, name from campus_exam_sections where college_id='{C}'") if r["branch_id"] in branches}
    class_teacher = {r["section_id"] for r in rows(f"select section_id from campus_exam_class_teachers where college_id='{C}'")}
    profiles = [r for r in rows(f"select student_id, section_id, semester from campus_exam_student_profile where college_id='{C}'")
                if r["section_id"] is not None and r["student_id"] in st]
    electives = [r for r in rows(f"select subject_id, student_id, created_at from campus_exam_subject_students where college_id='{C}'")
                 if r["subject_id"] in subjects and r["student_id"] in st]
    reglog = rows(f"select subject_id, action, created_at from campus_exam_registration_log where college_id='{C}'")
    programmes = rows(f"select name, name_key, course_years from college_programmes where college_id='{C}'")
    prog_by_key = {r["name_key"]: r for r in programmes}

    def cyc(p):
        c = cycles[p["cycle_id"]]
        return f"{c['name']} · {c['academic_year']}"

    def subj(sid):
        sj = subjects.get(sid)
        return f"{sj['code']} · {sj['name']}" if sj else "Unknown"

    def sub_branch(p):
        return branches.get(subjects[p["subject_id"]]["branch_id"]) or "Unknown"

    def sem(v):
        return f"Semester {v}" if v is not None else "Unknown"

    yr = lambda v: v[:4] if v else "Unknown"
    papers_l = list(papers.values())
    pdims = {"CYCLE": cyc, "SUBJECT": lambda p: subj(p["subject_id"]), "TYPE": lambda p: cycles[p["cycle_id"]]["kind"], "BRANCH": sub_branch,
             "YEAR": lambda p: yr(p["starts_at"])}
    pmonth = lambda p: month(p["starts_at"])
    held = lambda p: p["ends_at"] < dbnow
    pct = lambda xs, ok: rate(xs, ok)

    def wrap(p, s, **kw):
        return {"p": p, "s": s, **kw}

    sdims_x = {"CYCLE": lambda x: cyc(x["p"]), "SUBJECT": lambda x: subj(x["p"]["subject_id"]), "TYPE": lambda x: cycles[x["p"]["cycle_id"]]["kind"],
               "BRANCH": lambda x: br(x["s"]), "GENDER": lambda x: gender(x["s"]["gender"]), "BATCH": lambda x: x["s"]["batch_year"] or "Unknown",
               "YEAR": lambda x: yr(x["p"]["starts_at"])}
    xmonth = lambda x: month(x["p"]["starts_at"])
    reg = [wrap(papers[r["paper_id"]], st[r["student_id"]]) for r in ex_ps]
    submitted_pairs = {(a["test_id"], a["user_id"]) for a in attempts}
    best = {}
    for a in attempts:
        if a["test_id"] in paper_by_test and a["score"] is not None and num(a["max_score"]) and num(a["max_score"]) > 0:
            k = (a["test_id"], a["user_id"])
            best[k] = max(best.get(k, -1.0), 100.0 * num(a["score"]) / num(a["max_score"]))
    written = [wrap(paper_by_test[t], by_user[u], pct=v) for (t, u), v in best.items()]
    rolls = [wrap(papers[r["paper_id"]], st[r["student_id"]], status=r["status"]) for r in ex_rc]
    seats = [wrap(papers[r["paper_id"]], st[r["student_id"]], lab=labs[r["lab_id"]]["name"]) for r in ex_seats]
    appear = [x for x in reg if x["p"]["test_id"] and held(x["p"])]
    members_active = [m for m in members.values() if m["status"] == "ACTIVE"]
    ddims = {"LAB": lambda d: labs[d["lab_id"]]["name"], "ROLE": lambda d: members[d["member_id"]]["role"], "YEAR": lambda d: yr(d["starts_at"])}
    dmonth = lambda d: month(d["starts_at"])
    ndims = {"TYPE": lambda n: n["scope"], "YEAR": lambda n: yr(n["created_at"])}
    nrc = [wrap(None, st[r["student_id"]], n=notices[r["notice_id"]], read=r["read_at"]) for r in notice_rcp]
    nrdims = {"NOTICE": lambda x: x["n"]["title"], "TYPE": lambda x: x["n"]["scope"], "BRANCH": lambda x: br(x["s"]), "BATCH": lambda x: x["s"]["batch_year"] or "Unknown",
              "YEAR": lambda x: yr(x["n"]["created_at"])}
    mrc = [{"m": messages[r["message_id"]], "read": r["read_at"]} for r in message_rcp]
    sec_items = list(sections.values())
    sec_dims = {"BRANCH": lambda x: branches[x["branch_id"]], "BATCH": lambda x: x["batch_year"] or "Unknown"}
    prof = [wrap(sections.get(r["section_id"]), st[r["student_id"]], sem=r["semester"]) for r in profiles]
    pr_dims = {"BRANCH": lambda x: br(x["s"]), "BATCH": lambda x: x["s"]["batch_year"] or "Unknown", "GENDER": lambda x: gender(x["s"]["gender"]),
               "SECTION": lambda x: f"{branches.get(x['s']['branch_id']) or '?'} · {x['p']['batch_year']} · {x['p']['name']}" if x["p"] else "Unknown",
               "SEMESTER": lambda x: sem(x["sem"])}
    el = [wrap(subjects[r["subject_id"]], st[r["student_id"]], at=r["created_at"]) for r in electives]
    eldims = {"SUBJECT": lambda x: subj(x["p"]["id"]), "BRANCH": lambda x: br(x["s"]), "GENDER": lambda x: gender(x["s"]["gender"]),
              "BATCH": lambda x: x["s"]["batch_year"] or "Unknown", "YEAR": lambda x: yr(x["at"])}

    def prog_name(s):
        key = "".join(ch for ch in (s["degree"] or "").lower() if ch.isalnum() and ch.isascii())
        pr = prog_by_key.get(key)
        return pr["name"] if pr else "Not in the list"

    students_prog = [wrap(None, s_) for s_ in students]
    spdims = {"PROGRAMME": lambda x: prog_name(x["s"]), "BRANCH": lambda x: br(x["s"]), "GENDER": lambda x: gender(x["s"]["gender"]),
              "BATCH": lambda x: x["s"]["batch_year"] or "Unknown"}
    distinct_s = lambda xs: float(len({x["s"]["id"] for x in xs}))
    total = lambda f: (lambda xs: float(sum(f(x) for x in xs)))
    EXAM = {
        "exam_cycles": (list(cycles.values()), {"STATUS": lambda c: c["status"], "TYPE": lambda c: c["kind"], "YEAR": lambda c: yr(c["created_at"])},
                        lambda c: month(c["created_at"]), count),
        "exam_papers": (papers_l, {**pdims, "STATUS": lambda p: p["status"]}, pmonth, count),
        "exam_paper_approval_rate": (papers_l, pdims, pmonth, lambda xs: rate(xs, lambda p: p["status"] == "APPROVED")),
        "exam_marks_locked_rate": ([p for p in papers_l if held(p)], pdims, pmonth, lambda xs: rate(xs, lambda p: p["marks_locked_at"] is not None)),
        "exam_seats_told_rate": ([p for p in papers_l if p["id"] in seated_papers], pdims, pmonth, lambda xs: rate(xs, lambda p: p["seats_sent_at"] is not None)),
        "exam_reminders_sent": (papers_l, pdims, pmonth, total(lambda p: (p["reminded_day_at"] is not None) + (p["reminded_soon_at"] is not None))),
        "exam_registrations": (reg, sdims_x, xmonth, count),
        "exam_students_examined": (reg, sdims_x, xmonth, distinct_s),
        "exam_appearance_rate": (appear, sdims_x, xmonth, lambda xs: rate(xs, lambda x: (x["p"]["test_id"], x["s"]["user_id"]) in submitted_pairs)),
        "exam_papers_written": (written, sdims_x, xmonth, count),
        "exam_avg_score": (written, sdims_x, xmonth, avg_of(lambda x: x["pct"], 1)),
        "exam_rollcall": (rolls, {**sdims_x, "STATUS": lambda x: x["status"]}, xmonth, count),
        "exam_attendance_rate": (rolls, sdims_x, xmonth, lambda xs: rate(xs, lambda x: x["status"] == "PRESENT")),
        "exam_seats_allotted": (seats, {**sdims_x, "LAB": lambda x: x["lab"]}, xmonth, count),
        "exam_labs": (list(labs.values()), {}, None, count),
        "exam_lab_capacity": (list(labs.values()), {"LAB": lambda l: l["name"]}, None, total(lambda l: int(l["capacity"]))),
        "exam_duties": (duties, ddims, dmonth, count),
        "exam_invigilators": (duties, ddims, dmonth, lambda xs: float(len({d["member_id"] for d in xs}))),
        "exam_notices": (list(notices.values()), ndims, lambda n: month(n["created_at"]), count),
        "exam_notice_read_rate": (nrc, nrdims, lambda x: month(x["n"]["created_at"]), lambda xs: rate(xs, lambda x: x["read"] is not None)),
        "exam_messages": (list(messages.values()), {"TYPE": lambda m: m["kind"], "YEAR": lambda m: yr(m["created_at"])}, lambda m: month(m["created_at"]), count),
        "exam_message_read_rate": (mrc, {"TYPE": lambda x: x["m"]["kind"], "YEAR": lambda x: yr(x["m"]["created_at"])}, lambda x: month(x["m"]["created_at"]),
                                   lambda xs: rate(xs, lambda x: x["read"] is not None)),
        "exam_staff": (members_active, {"ROLE": lambda m: m["role"]}, None, count),
        "exam_subjects": ([x for x in subjects.values() if x["active"] == "1"],
                          {"BRANCH": lambda x: branches.get(x["branch_id"]) or "Common", "SEMESTER": lambda x: sem(x["semester"]),
                           "TYPE": lambda x: "Elective" if x["elective"] == "1" else "Core"}, None, count),
        "exam_sections": (sec_items, sec_dims, None, count),
        "exam_class_teacher_coverage": (sec_items, sec_dims, None, lambda xs: rate(xs, lambda x: x["id"] in class_teacher)),
        "exam_students_in_sections": (prof, pr_dims, None, count),
        "exam_elective_registrations": (el, eldims, lambda x: month(x["at"]), count),
        "exam_registration_changes": (reglog, {"TYPE": lambda r: r["action"], "SUBJECT": lambda r: subj(r["subject_id"]), "YEAR": lambda r: yr(r["created_at"])},
                                      lambda r: month(r["created_at"]), count),
        "programmes": (programmes, {}, None, count),
        "programme_course_years": (programmes, {"PROGRAMME": lambda r: r["name"]}, None, lambda xs: float(max((int(r["course_years"]) for r in xs), default=0))),
        "students_by_programme": (students_prog, spdims, None, count),
    }
    M.update(EXAM)


    # ---------------- the wider numbers: plain SELECTs again, counted here
    dtm = lambda v: datetime.strptime(v[:19], "%Y-%m-%d %H:%M:%S") if v else None
    dday = lambda v: datetime.strptime(v[:10], "%Y-%m-%d") if v else None
    now = dtm(dbnow)
    today_d = now.replace(hour=0, minute=0, second=0, microsecond=0)
    ist_day = lambda v: (dtm(v) + timedelta(minutes=330)).strftime("%Y-%m-%d")
    unk = lambda v: (v or "").strip() or "Unknown"
    cname = lambda cid: (companies.get(cid) or {}).get("name")
    mins = lambda a, b: int((dtm(b) - dtm(a)).total_seconds() / 60)       # whole minutes, towards zero like timestampdiff
    hrs = lambda a, b: int((dtm(b) - dtm(a)).total_seconds() / 3600)
    drv = {r["id"]: r for r in rows(f"select id, company_id, title, drive_type, status, drive_date, registration_deadline, min_cgpa, min_tenth, min_twelfth, max_active_backlogs, "
                                    f"max_gap_years, batch_years, branch_ids, bond_months, stipend_monthly, mode, location, ctc_lpa, deleted_at from college_drives where college_id='{C}'")}
    drv_live = [d for d in drv.values() if d["deleted_at"] is None]
    drive_label = lambda did, name: f"{drv[did]['title'] if did in drv else 'Direct offer'} \u00b7 {name or '-'}"
    test_mode = {r["id"]: r["mode"] for r in rows("select id, mode from prep_tests")}
    submitted_users = {a["user_id"] for a in attempts}
    code_users = {x["user_id"] for x in subs}

    def engagement(s):
        t, c = s["user_id"] in submitted_users, s["user_id"] in code_users
        return "Tests and Code ground" if t and c else "Tests only" if t else "Code ground only" if c else "Neither"
    sdims.update({"DEGREE": lambda s: unk(s["degree"]) if (s["degree"] or "").strip() else "Not given",
                  "GAP": lambda s: "Not given" if s["gap_years"] is None else "No gap" if int(s["gap_years"]) == 0 else "1 year" if int(s["gap_years"]) == 1 else "2+ years",
                  "ENGAGEMENT": engagement})
    oxs = [o for o in rows(f"select student_id, company_id, drive_id, ctc_lpa, tier_rank, offer_date, status, joining_date, offer_letter_file_id from college_offers where college_id='{C}'")
           if o["student_id"] in st]
    oxa = [o for o in oxs if o["status"] in ACTIVE]
    odims["DRIVE"] = lambda o: drive_label(o["drive_id"], cname(o["company_id"]))
    odims_ns = {k: v for k, v in odims.items() if k != "STATUS"}
    omo = lambda o: month(o["offer_date"])
    adims["DRIVE"] = lambda a: drive_label(a["drive_id"], cname((drv.get(a["drive_id"]) or {}).get("company_id")))
    adims["SOURCE"] = lambda a: unk(a["source"])
    adims["GENDER"] = lambda a: gender(st[a["student_id"]]["gender"])
    adims_ns = {k: v for k, v in adims.items() if k != "STATUS"}
    amo = lambda a: month(a["created_at"])
    ddims = {"STATUS": lambda d: d["status"], "TYPE": lambda d: d["drive_type"], "COMPANY": lambda d: comp(d["company_id"]), "MODE": lambda d: unk(d["mode"]),
             "LOCATION": lambda d: unk(d["location"]), "YEAR": lambda d: yr(d["drive_date"])}
    ddims_ns = {k: v for k, v in ddims.items() if k != "STATUS"}
    dmo = lambda d: month(d["drive_date"])
    M["drives"] = (drv_live, ddims, dmo, count)
    M["avg_drive_ctc"] = ([d for d in drv_live if d["ctc_lpa"] is not None], ddims_ns, dmo, avg_of(lambda d: num(d["ctc_lpa"]), 2))
    bonded = [d for d in drv_live if d["bond_months"] is not None and int(d["bond_months"]) > 0]
    M["offer_joining_rate"] = ([o for o in oxs if o["status"] in PLACED], odims_ns, omo, lambda xs: rate(xs, lambda o: o["status"] == "JOINED"))
    M["offer_joining_days"] = ([o for o in oxa if o["joining_date"] and o["offer_date"]], odims_ns, omo, avg_of(lambda o: (dday(o["joining_date"]) - dday(o["offer_date"])).days, 1))
    M["offer_letter_rate"] = (oxa, odims_ns, omo, lambda xs: rate(xs, lambda o: o["offer_letter_file_id"] is not None))
    M["linkedin_github_rate"] = (students, sdims, None, lambda xs: rate(xs, lambda s: bool((s["linkedin_url"] or "").strip()) or bool((s["github_url"] or "").strip())))
    M["avg_drive_stipend"] = ([d for d in drv_live if d["stipend_monthly"] is not None and num(d["stipend_monthly"]) > 0], ddims_ns, dmo, avg_of(lambda d: num(d["stipend_monthly"]), 0))
    M["drives_with_bond"] = (bonded, ddims, dmo, count)
    M["avg_bond_months"] = (bonded, ddims_ns, dmo, avg_of(lambda d: float(d["bond_months"]), 1))

    # eligibility: the drive's academic rules, or the placement cell's hand-made include / exclude
    ovr = {(r["drive_id"], r["student_id"]): r for r in rows(f"select drive_id, student_id, action, created_at from college_eligibility_overrides where college_id='{C}'")}
    csv_ = lambda v: {x.lower() for x in (v or "").replace(" ", "").replace(";", ",").split(",") if x}
    app_of = {(a["drive_id"], a["student_id"]): a for a in apps if a["status"] != "WITHDRAWN"}

    def eligible_for(d, s):
        o = ovr.get((d["id"], s["id"]))
        if o is not None:
            return o["action"] == "INCLUDE"
        if d["min_cgpa"] is not None and not (s["cgpa"] is not None and num(s["cgpa"]) >= num(d["min_cgpa"])): return False
        if d["min_tenth"] is not None and not (s["tenth_percent"] is not None and num(s["tenth_percent"]) >= num(d["min_tenth"])): return False
        if d["min_twelfth"] is not None and not (s["twelfth_percent"] is not None and num(s["twelfth_percent"]) >= num(d["min_twelfth"])): return False
        if d["max_active_backlogs"] is not None and int(s["active_backlogs"] or 0) > int(d["max_active_backlogs"]): return False
        if d["max_gap_years"] is not None and int(s["gap_years"] or 0) > int(d["max_gap_years"]): return False
        if (d["branch_ids"] or "").strip() and (s["branch_id"] or "").lower() not in csv_(d["branch_ids"]): return False
        if (d["batch_years"] or "").strip() and str(s["batch_year"]) not in csv_(d["batch_years"]): return False
        return True
    pairs = [{"d": d, "s": s, "applied": (d["id"], s["id"]) in app_of} for d in drv_live if d["status"] in ("PUBLISHED", "ONGOING", "COMPLETED")
             for s in eligible if eligible_for(d, s)]
    edims = {"COMPANY": lambda x: comp(x["d"]["company_id"]), "DRIVE": lambda x: drive_label(x["d"]["id"], cname(x["d"]["company_id"])), "BRANCH": lambda x: br(x["s"]),
             "BATCH": lambda x: x["s"]["batch_year"] or "Unknown", "TYPE": lambda x: x["d"]["drive_type"] or "Unknown", "GENDER": lambda x: gender(x["s"]["gender"])}
    emo = lambda x: month(x["d"]["drive_date"])
    M["drive_eligible_students"] = (pairs, edims, emo, count)
    M["drive_apply_rate"] = (pairs, edims, emo, lambda xs: rate(xs, lambda x: x["applied"]))
    M["drive_not_applied"] = ([x for x in pairs if not x["applied"]], edims, emo, count)
    ovr_items = [{"o": o, "d": drv[o["drive_id"]], "s": st[o["student_id"]]} for o in ovr.values() if o["drive_id"] in drv and o["student_id"] in st]
    M["eligibility_overrides"] = (ovr_items, {"ACTION": lambda x: "Included" if x["o"]["action"] == "INCLUDE" else "Excluded", "COMPANY": lambda x: comp(x["d"]["company_id"]),
                                             "BRANCH": lambda x: br(x["s"]), "BATCH": lambda x: x["s"]["batch_year"] or "Unknown"}, lambda x: month(x["o"]["created_at"]), count)
    M["application_withdrawal_rate"] = (apps, adims_ns, amo, lambda xs: rate(xs, lambda a: a["status"] == "WITHDRAWN"))
    M["apply_days_before_deadline"] = ([a for a in apps if (drv.get(a["drive_id"]) or {}).get("registration_deadline") and a["status"] != "WITHDRAWN"], adims_ns, amo,
                                       lambda xs: rnd(sum(hrs(a["created_at"], drv[a["drive_id"]]["registration_deadline"]) for a in xs) / len(xs) / 24, 1) if xs else None)

    # interviews and their scorecards
    slx = rows(f"select drive_id, status, starts_at, reschedule_count, reminder_sent_at, meeting_link, room, panel_name from college_interview_slots where college_id='{C}'")
    smode = lambda i: "Online" if (i["meeting_link"] or "").strip() else "In person" if (i["room"] or "").strip() else "Not set"
    sldims = {"COMPANY": lambda i: drive_comp(i["drive_id"]), "MODE": smode, "PANEL": lambda i: unk(i["panel_name"]), "YEAR": lambda i: yr(i["starts_at"])}
    smo = lambda i: month(i["starts_at"])
    M["interviews"] = (slx, {**sldims, "STATUS": lambda i: i["status"]}, smo, count)
    M["interview_reschedule_rate"] = (slx, sldims, smo, lambda xs: rate(xs, lambda i: int(i["reschedule_count"]) > 0))
    M["interview_no_show_rate"] = ([i for i in slx if i["status"] in ("COMPLETED", "NO_SHOW")], sldims, smo, lambda xs: rate(xs, lambda i: i["status"] == "NO_SHOW"))
    M["interview_reminder_rate"] = ([i for i in slx if i["status"] in ("SCHEDULED", "COMPLETED")], sldims, smo, lambda xs: rate(xs, lambda i: i["reminder_sent_at"] is not None))
    cards = [dict(r, a=app_by_id[r["application_id"]]) for r in rows(f"select round_id, application_id, technical, communication, attitude, created_at from college_round_scorecards where college_id='{C}'")
             if r["application_id"] in app_by_id]
    cdims_ = {"COMPANY": lambda x: drive_comp(x["a"]["drive_id"]), "BRANCH": lambda x: br(st[x["a"]["student_id"]]),
              "BATCH": lambda x: st[x["a"]["student_id"]]["batch_year"] or "Unknown", "ROUND": lambda x: (rounds.get(x["round_id"]) or {}).get("round_type") or "Unknown"}
    for col in ("technical", "communication", "attitude"):
        M[f"interview_{col}_rating"] = ([x for x in cards if x[col] is not None], cdims_, lambda x: month(x["created_at"]), avg_of(lambda x, c=col: float(x[c]), 2))

    # companies
    comp_live = [c for c in companies.values() if c["deleted_at"] is None]
    kdims = {"STATUS": lambda c: c["mou_status"], "INDUSTRY": lambda c: unk(c["industry"]), "LOCATION": lambda c: unk(c["hq_location"])}
    contact_cos = {r["company_id"] for r in rows(f"select company_id from college_company_contacts where college_id='{C}'")}
    hired_batches = defaultdict(set)
    for o in oxa:
        if st[o["student_id"]]["batch_year"] is not None:
            hired_batches[o["company_id"]].add(st[o["student_id"]]["batch_year"])
    soon = lambda c: c["mou_expiry"] and today_d <= dday(c["mou_expiry"]) <= today_d + timedelta(days=90)
    M["companies"] = (comp_live, kdims, None, count)
    M["new_companies"] = (comp_live, {**kdims, "YEAR": lambda c: yr(c["created_at"])}, lambda c: month(c["created_at"]), count)
    M["mou_expiring_soon"] = ([c for c in comp_live if soon(c)], kdims, None, count)
    M["follow_ups_overdue"] = ([c for c in comp_live if c["next_follow_up"] and dday(c["next_follow_up"]) < today_d], kdims, None, count)
    M["company_contact_coverage"] = (comp_live, kdims, None, lambda xs: rate(xs, lambda c: c["id"] in contact_cos))
    M["repeat_companies"] = ([c for c in comp_live if len(hired_batches.get(c["id"], ())) >= 2], kdims, None, count)
    fbk = rows(f"select company_id, rating, created_at from college_company_feedback where college_id='{C}'")
    fdims = {"COMPANY": lambda f: comp(f["company_id"]), "YEAR": lambda f: yr(f["created_at"])}
    M["company_rating"] = ([f for f in fbk if f["rating"] is not None], fdims, lambda f: month(f["created_at"]), avg_of(lambda f: float(f["rating"]), 2))
    M["company_feedback_count"] = (fbk, fdims, lambda f: month(f["created_at"]), count)

    # documents
    docs = [d for d in rows(f"select student_id, doc_type, verification_status, created_at, verified_at from college_student_documents where college_id='{C}'") if d["student_id"] in st]
    docd = {"TYPE": lambda d: d["doc_type"], "BRANCH": lambda d: br(st[d["student_id"]]), "BATCH": lambda d: st[d["student_id"]]["batch_year"] or "Unknown"}
    M["documents_verify_days"] = ([d for d in docs if d["verified_at"]], docd, None, lambda xs: rnd(sum(hrs(d["created_at"], d["verified_at"]) for d in xs) / len(xs) / 24, 1) if xs else None)
    M["documents_pending_over_week"] = ([d for d in docs if d["verification_status"] == "PENDING" and dtm(d["created_at"]) < now - timedelta(days=7)], docd, None, count)

    # tests and Code ground
    atx = [a for a in rows("select user_id, test_id, score, max_score, submitted_at, auto_submit_reason, extra_minutes, review_status from prep_attempts where submitted_at is not null")
           if a["user_id"] in by_user]
    tdims["GENDER"] = lambda a: gender(by_user[a["user_id"]]["gender"])
    tdims["MODE"] = lambda a: unk(test_mode.get(a["test_id"]))
    tmo = lambda a: month(a["submitted_at"])
    M["test_auto_submits"] = ([a for a in atx if a["auto_submit_reason"] is not None], {**tdims, "REASON": lambda a: a["auto_submit_reason"]}, tmo, count)
    M["attempts_with_extra_time"] = ([a for a in atx if a["extra_minutes"] is not None and int(a["extra_minutes"]) > 0], tdims, tmo, count)
    M["test_reviews_pending"] = ([a for a in atx if a["review_status"] == "PENDING"], tdims, tmo, count)
    ptests = rows(f"select id, mode, published, results_released, created_at from prep_tests where college_id='{C}'")
    ptd = {"MODE": lambda t: unk(t["mode"]), "YEAR": lambda t: yr(t["created_at"])}
    M["college_tests"] = (ptests, {**ptd, "STATUS": lambda t: "Published" if t["published"] == "1" else "Draft"}, lambda t: month(t["created_at"]), count)
    M["test_results_released_rate"] = ([t for t in ptests if t["published"] == "1"], ptd, lambda t: month(t["created_at"]), lambda xs: rate(xs, lambda t: t["results_released"] == "1"))
    M["test_participation_rate"] = (students, sdims, None, lambda xs: rate(xs, lambda s: s["user_id"] in submitted_users))
    M["code_practice_days"] = (subs, {"BRANCH": lambda x: br(cu(x)), "BATCH": lambda x: cu(x)["batch_year"] or "Unknown", "GENDER": lambda x: gender(cu(x)["gender"])},
                               lambda x: ist_month(x["created_at"]), lambda xs: float(len({(x["user_id"], ist_day(x["created_at"])) for x in xs})))
    app_students = {a["student_id"] for a in apps}
    M["at_risk_students"] = ([s for s in eligible if s["id"] not in placed_ids and s["id"] not in app_students and s["user_id"] not in submitted_users], sdims, None, count)

    # AI interviews
    xdims["GENDER"] = lambda x: gender(st[x["student_id"]]["gender"])
    xdims["SOURCE"] = lambda x: x["credit_source"]
    M["ai_interviews"][1].update({"GENDER": xdims["GENDER"], "SOURCE": xdims["SOURCE"]})
    xmo = lambda x: month(x["started_at"])
    recs = {r["session_id"]: r["recommendation"] for r in rows("select session_id, recommendation from ai_interview_reports")}
    M["ai_interview_completion_rate"] = (sessions, xdims, xmo, lambda xs: rate(xs, lambda x: x["status"] == "COMPLETED"))
    M["ai_readiness"] = ([x for x in sessions if x["id"] in recs], {**xdims, "READINESS": lambda x: {"READY": "Ready", "ALMOST_READY": "Almost ready"}.get(recs[x["id"]], "Needs practice")}, xmo, count)
    sess_by = {x["id"]: x for x in sessions}
    ansr = [dict(r, x=sess_by[r["session_id"]]) for r in rows("select session_id, input_mode, words_per_minute, answered_at from ai_interview_answers") if r["session_id"] in sess_by]
    ad = {"BRANCH": lambda r: br(st[r["x"]["student_id"]]), "BATCH": lambda r: st[r["x"]["student_id"]]["batch_year"] or "Unknown", "TYPE": lambda r: r["x"]["interview_type"]}
    amo2 = lambda r: month(r["answered_at"])
    M["ai_voice_answer_rate"] = (ansr, ad, amo2, lambda xs: rate(xs, lambda r: r["input_mode"] == "VOICE"))
    M["ai_speaking_pace"] = ([r for r in ansr if r["words_per_minute"] is not None and float(r["words_per_minute"]) > 0], ad, amo2, avg_of(lambda r: float(r["words_per_minute"]), 0))
    pur = rows(f"select status, amount_paise, created_at from interview_purchases where college_id='{C}'")
    pd_ = {"YEAR": lambda p: yr(p["created_at"])}
    M["interview_purchases"] = (pur, {**pd_, "STATUS": lambda p: p["status"]}, lambda p: month(p["created_at"]), count)
    M["interview_purchase_amount"] = ([p for p in pur if p["status"] == "PAID"], pd_, lambda p: month(p["created_at"]), lambda xs: rnd(sum(float(p["amount_paise"]) for p in xs) / 100, 0) if xs else None)

    # NOC
    noc = [n for n in rows(f"select student_id, status, created_at, decided_at from off_campus_noc_requests where college_id='{C}'") if n["student_id"] in st]
    nd = {"BRANCH": lambda n: br(st[n["student_id"]]), "BATCH": lambda n: st[n["student_id"]]["batch_year"] or "Unknown"}
    nmo = lambda n: month(n["created_at"])
    M["noc_requests"] = (noc, {**nd, "STATUS": lambda n: n["status"]}, nmo, count)
    M["noc_approval_rate"] = ([n for n in noc if n["status"] in ("APPROVED", "REJECTED")], nd, nmo, lambda xs: rate(xs, lambda n: n["status"] == "APPROVED"))
    M["noc_decision_days"] = ([n for n in noc if n["decided_at"]], nd, nmo, lambda xs: rnd(sum(hrs(n["created_at"], n["decided_at"]) for n in xs) / len(xs) / 24, 1) if xs else None)

    # the team and what it did in the portal
    role_name = lambda r: {"COLLEGE_ADMIN": "Admin", "COLLEGE_COORDINATOR": "Coordinator"}.get(r, "Viewer")
    mem = rows(f"select role, status, last_login_at from college_members where college_id='{C}'")
    M["team_members"] = (mem, {"ROLE": lambda m: role_name(m["role"]), "STATUS": lambda m: m["status"]}, None, count)
    M["team_inactive_members"] = ([m for m in mem if m["status"] == "ACTIVE" and (m["last_login_at"] is None or dtm(m["last_login_at"]) < now - timedelta(days=30))],
                                  {"ROLE": lambda m: role_name(m["role"])}, None, count)
    inv = rows(f"select accepted_at, revoked_at, expires_at, created_at from college_invites where college_id='{C}'")
    M["team_invites"] = (inv, {"STATUS": lambda v: "Joined" if v["accepted_at"] else "Revoked" if v["revoked_at"] else "Expired" if dtm(v["expires_at"]) < now else "Waiting",
                               "YEAR": lambda v: yr(v["created_at"])}, lambda v: month(v["created_at"]), count)
    aud = rows(f"select entity_type, action, actor_name, created_at from college_audit_logs where college_id='{C}'")
    M["audit_events"] = (aud, {"TYPE": lambda a: unk(a["entity_type"]), "ACTION": lambda a: unk(a["action"]), "ACTOR": lambda a: unk(a["actor_name"]), "YEAR": lambda a: yr(a["created_at"])},
                         lambda a: month(a["created_at"]), count)
    imp = rows(f"select total_rows, error_rows, created_at from college_import_jobs where college_id='{C}' and dry_run = 0")
    M["import_jobs"] = (imp, {"YEAR": lambda j: yr(j["created_at"])}, lambda j: month(j["created_at"]), count)
    M["import_error_rate"] = (imp, {"YEAR": lambda j: yr(j["created_at"])}, lambda j: month(j["created_at"]),
                              lambda xs: rnd(100.0 * sum(int(j["error_rows"]) for j in xs) / sum(int(j["total_rows"]) for j in xs), 1) if xs and sum(int(j["total_rows"]) for j in xs) else None)
    sch = rows(f"select report_type, active, frequency from college_scheduled_reports where college_id='{C}'")
    M["scheduled_reports"] = (sch, {"TYPE": lambda r: unk(r["report_type"]), "STATUS": lambda r: "Active" if r["active"] == "1" else "Paused", "MODE": lambda r: r["frequency"]}, None, count)
    fil = rows(f"select category, size_bytes, created_at from college_files where college_id='{C}'")
    M["college_storage_mb"] = (fil, {"TYPE": lambda f: unk(f["category"]), "YEAR": lambda f: yr(f["created_at"])}, lambda f: month(f["created_at"]),
                               lambda xs: rnd(sum(float(f["size_bytes"]) for f in xs) / 1048576, 1) if xs else None)
    tk = rows(f"select status, category, created_at, replied_at from support_tickets where college_id='{C}'")
    tkd = {"TYPE": lambda t: unk(t["category"]), "YEAR": lambda t: yr(t["created_at"])}
    M["support_tickets"] = (tk, {**tkd, "STATUS": lambda t: t["status"]}, lambda t: month(t["created_at"]), count)
    M["support_reply_hours"] = ([t for t in tk if t["replied_at"]], tkd, lambda t: month(t["created_at"]),
                                lambda xs: rnd(sum(mins(t["created_at"], t["replied_at"]) for t in xs) / len(xs) / 60, 1) if xs else None)

    # extra examination numbers
    def proctor(p):
        parts = [n for n, c in (("Camera", "proctor_camera"), ("Voice", "proctor_voice"), ("Tab switch", "proctor_tab_switch"), ("Screen", "proctor_screen"),
                                ("Full screen", "proctor_fullscreen")) if p[c] == "1"]
        return ", ".join(parts) or "No proctoring"
    M["exam_proctoring_setup"] = (papers_l, {**pdims, "PROCTOR": proctor}, pmonth, count)
    M["exam_paper_approval_hours"] = ([p for p in papers_l if p["approved_at"] and p["uploaded_at"]], pdims, pmonth,
                                      lambda xs: rnd(sum(mins(p["uploaded_at"], p["approved_at"]) for p in xs) / len(xs) / 60, 1) if xs else None)
    M["exam_duty_hours"] = (duties, {"LAB": lambda d: labs[d["lab_id"]]["name"], "ROLE": lambda d: members[d["member_id"]]["role"], "YEAR": lambda d: yr(d["starts_at"])},
                            lambda d: month(d["starts_at"]), lambda xs: rnd(sum(mins(d["starts_at"], d["ends_at"]) for d in xs) / 60, 1))
    seat_n = defaultdict(int)
    for r in all_seats:
        seat_n[(r["paper_id"], r["lab_id"])] += 1
    util = [{"p": papers[pid], "lab": labs[lid], "n": n} for (pid, lid), n in seat_n.items() if pid in papers and lid in labs and int(labs[lid]["capacity"]) > 0]
    M["exam_lab_utilisation"] = (util, {"CYCLE": lambda x: cyc(x["p"]), "SUBJECT": lambda x: subj(x["p"]["subject_id"]), "TYPE": lambda x: cycles[x["p"]["cycle_id"]]["kind"],
                                        "BRANCH": lambda x: sub_branch(x["p"]), "LAB": lambda x: x["lab"]["name"], "YEAR": lambda x: yr(x["p"]["starts_at"])},
                                 lambda x: month(x["p"]["starts_at"]), lambda xs: rnd(sum(100.0 * x["n"] / int(x["lab"]["capacity"]) for x in xs) / len(xs), 1) if xs else None)
    with_files = {r["notice_id"] for r in rows("select notice_id from campus_exam_notice_files")}
    M["exam_notices_with_files_rate"] = (list(notices.values()), ndims, lambda n: month(n["created_at"]), lambda xs: rate(xs, lambda n: n["id"] in with_files))
    M["exam_message_read_hours"] = ([x for x in mrc if x["read"]], {"TYPE": lambda x: x["m"]["kind"], "YEAR": lambda x: yr(x["m"]["created_at"])}, lambda x: month(x["m"]["created_at"]),
                                    lambda xs: rnd(sum(mins(x["m"]["created_at"], x["read"]) for x in xs) / len(xs) / 60, 1) if xs else None)
    sdims_x["SCORE_BAND"] = lambda x: "Below 40%" if x["pct"] < 40 else "40-60%" if x["pct"] < 60 else "60-80%" if x["pct"] < 80 else "80% and above"
    M["offcampus_applications"][1].update({"TYPE": lambda o: unk((ocjobs.get(o["job_id"]) or {}).get("job_type")), "MODE": lambda o: unk((ocjobs.get(o["job_id"]) or {}).get("work_mode"))})

    units = {m["key"]: m["unit"] for m in catalog["metrics"]}

    def expected(metric, dim):
        if metric == "placement_funnel":
            ids = {s["id"] for s in eligible}
            applied = {a["student_id"] for a in apps if a["status"] != "WITHDRAWN" and a["student_id"] in ids}
            short = {a["student_id"] for a in apps if a["status"] in ("SHORTLISTED", "IN_PROCESS", "SELECTED") and a["student_id"] in ids}
            sel = {a["student_id"] for a in apps if a["status"] == "SELECTED" and a["student_id"] in ids}
            return {"Eligible": float(len(ids)), "Applied": float(len(applied)), "Shortlisted": float(len(short)),
                    "Selected": float(len(sel)), "Placed": float(len(placed_ids & ids))}
        items, dims, mfun, agg = M[metric]
        if dim == "NONE":
            return agg(items)
        groups = defaultdict(list)
        if dim == "MONTH":
            months = list(window)
            later = sorted({mfun(x) for x in items if mfun(x) and mfun(x) > window[-1]})
            if later:  # scheduled later (upcoming drives, interviews): the portal draws the months up to the last one
                y, m = map(int, window[-1].split("-"))
                while months[-1] < later[-1]:
                    m += 1
                    if m == 13:
                        y, m = y + 1, 1
                    months.append(f"{y:04d}-{m:02d}")
            for x in items:
                k = mfun(x)
                if k in months:
                    groups[k].append(x)
            out = {k: (agg(groups[k]) if groups[k] else (0.0 if units[metric] == "COUNT" else None)) for k in months}
            keys = list(out)
            while keys and not out[keys[0]]:  # leading months with nothing are not drawn
                out.pop(keys.pop(0))
            return out
        for x in items:
            label = str(dims[dim](x))
            if dim == "YEAR" and label == "Unknown":  # a row without a date is in no calendar year
                continue
            groups[label].append(x)
        out = {k: agg(v) for k, v in groups.items()}
        if dim == "BATCH" and units[metric] == "COUNT":  # every batch of the college is listed, 0 when it has nothing yet
            for b in {str(x["batch_year"]) for x in students if x["batch_year"]}:
                out.setdefault(b, 0.0)
        return out

    # ---------------- ask the portal, compare
    jobs = [(m["key"], d) for m in catalog["metrics"] for d in m["dimensions"]]
    skipped = [f"{k}/{d}" for k, d in jobs if k != "placement_funnel" and (k not in M or (d not in ("NONE", "MONTH") and d not in M[k][1]))]
    jobs = [j for j in jobs if f"{j[0]}/{j[1]}" not in skipped]
    if skipped:
        print("Not checked by this script (no independent count written for them yet):", ", ".join(skipped), "\n")
    ok = bad = 0
    report = []
    for i in range(0, len(jobs), 12):
        chunk = jobs[i:i + 12]
        for kind in ("KPI", "CHART"):
            part = [(k, d) for k, d in chunk if (d == "NONE") == (kind == "KPI")]
            if not part:
                continue
            # a complete split (every branch, status, tier...) is asked without a limit: all its groups must come back
            spec = {"title": "verify", "widgets": [{"title": f"{k}:{d}", "type": "KPI" if d == "NONE" else "TABLE" if d == "STUDENT" else "BAR", "metric": k, "dimension": d,
                                                    "limit": 50 if d == "STUDENT" else None if d in COMPLETE else 20, "size": "md"} for k, d in part]}
            got = call("POST", "/api/v1/cxo/dashboards/run", {"spec": spec}, tok)["data"]
            for (k, d), w in zip(part, got):
                exp = expected(k, d)
                if d == "NONE":
                    g = w["value"]
                    good = (g is None and (exp is None or exp == 0)) or (g is not None and exp is not None and abs(g - exp) <= TOL)
                    shown = f"{g}"
                else:
                    g = dict(zip(w["labels"], w["values"]))
                    exp = {k2: v for k2, v in exp.items()}
                    if d == "STUDENT" and len(exp) > 50:  # the list shows the 50 highest CGPAs (ties by name); every row must be right
                        top = sorted(exp.items(), key=lambda kv: (-(kv[1] if kv[1] is not None else -1), kv[0]))[:50]
                        cut = top[-1][1]
                        exp = {k2: v for k2, v in exp.items() if k2 in g or (v is not None and cut is not None and v > cut)}
                    if w.get("groups") and d not in COMPLETE:  # a ranking cut to its top N: it says how many there are, and shows the highest
                        rest = [v for k2, v in exp.items() if k2 not in g and v is not None]
                        lowest = min((v for v in g.values() if v is not None), default=None)
                        good = (w["groups"] == len(exp) and set(g) <= set(exp)
                                and all((g[x] is None and exp[x] is None) or (g[x] is not None and exp[x] is not None and abs(g[x] - exp[x]) <= TOL) for x in g)
                                and (lowest is None or all(v <= lowest + TOL for v in rest)))
                        shown = f"top {len(g)} of {w['groups']} groups"
                    else:
                        good = set(g) == set(exp) and all((g[x] is None and exp[x] is None) or
                                                          (g[x] is not None and exp[x] is not None and abs(g[x] - exp[x]) <= TOL) for x in exp)
                        shown = f"{len(g)} groups"
                ok += good
                bad += not good
                report.append((good, k, d, shown, exp if not good else None, g if not good else None))
                print(f"{'OK  ' if good else 'DIFF'} {k:24s} {d:11s} {shown}")
                if not good:
                    print(f"       portal:   {g}\n       database: {exp}")
    # ---------------- filters: one value of a split (or a CGPA cut-off) narrows the rows; counted here from the same rows
    student_of = {"students_total": lambda s: s, "placed_students": lambda s: s, "placement_rate": lambda s: s, "unplaced_students": lambda s: s,
                  "unplaced_list": lambda s: s}
    for k in ("offers", "avg_ctc", "highest_ctc", "offer_decisions", "offer_acceptance_rate", "offers_by_ctc"):
        student_of[k] = lambda o: st[o["student_id"]]
    for k in ("code_submissions", "code_accept_rate", "code_active_coders", "code_problems_solved", "code_guides_read", "code_guide_readers"):
        student_of[k] = cu
    for k in ("exam_registrations", "exam_students_examined", "exam_appearance_rate", "exam_papers_written", "exam_avg_score", "exam_rollcall", "exam_attendance_rate",
              "exam_seats_allotted", "exam_notice_read_rate", "exam_students_in_sections", "exam_elective_registrations", "students_by_programme"):
        student_of[k] = lambda x: x["s"]  # these count rows of a student: a student filter applies
    top_company = max({comp(o["company_id"]) for o in active} or {"Unknown"}, key=lambda c: sum(1 for o in active if comp(o["company_id"]) == c))
    first_topic = next(iter(topic_title.values()), None)
    tries = [("GENDER", ["Female"]), ("COMPANY", [top_company]), ("DIFFICULTY", ["Hard"]), ("LANGUAGE", ["python"]), ("TYPE", ["INTERNSHIP"]),
             ("BACKLOG", ["With backlogs"])]
    two = sorted(set(branches.values()))[:2]
    if len(two) == 2:
        tries.append(("BRANCH", two))  # "CSE vs MECH": several branches compared
    if first_topic:
        tries.append(("TOPIC", [first_topic]))
    names = {m["key"] for m in catalog["metrics"]}
    for metric, (items, dims, mfun, agg) in M.items():
        if metric not in names or metric == "unplaced_list":
            continue
        cases = []
        for dim, values in tries:
            if dim in dims:
                cases.append(({"dimension": dim, "values": values}, lambda x, f=dims[dim], v=values: str(f(x)) in v))
            elif dim == "GENDER" and metric in student_of:
                cases.append(({"dimension": dim, "values": values}, lambda x, w=student_of[metric]: gender(w(x)["gender"]) == "Female"))
        if metric in student_of:
            cases.append(({"dimension": "CGPA_BAND", "min": 8}, lambda x, w=student_of[metric]: w(x)["cgpa"] is not None and float(w(x)["cgpa"]) >= 8))
            cases.append(({"dimension": "TWELFTH_BAND", "min": 80}, lambda x, w=student_of[metric]: w(x)["twelfth_percent"] is not None and float(w(x)["twelfth_percent"]) >= 80))
            cases.append(({"dimension": "TENTH_BAND", "max": 75}, lambda x, w=student_of[metric]: w(x)["tenth_percent"] is not None and float(w(x)["tenth_percent"]) <= 75))
            if "BACKLOG" not in dims:
                cases.append(({"dimension": "BACKLOG", "values": ["With backlogs"]}, lambda x, w=student_of[metric]: backlog(w(x)) == "With backlogs"))
        if "TIER" in odims and items is not None and metric in ("offers", "avg_ctc", "highest_ctc", "offer_decisions", "offer_acceptance_rate", "offers_by_ctc"):
            cases.append(({"dimension": "CTC_BAND", "min": 8}, lambda x: x["ctc_lpa"] is not None and float(x["ctc_lpa"]) >= 8))
        for f, keep in cases:
            spec = {"title": "f", "widgets": [{"title": metric, "type": "KPI", "metric": metric, "dimension": "NONE", "size": "sm", "filters": [f]}]}
            got = call("POST", "/api/v1/cxo/dashboards/run", {"spec": spec}, tok)["data"]
            if not got:  # the portal refused the filter for this metric: it then shows nothing, never a total
                continue
            exp = agg([x for x in items if keep(x)])
            g = got[0]["value"]
            good = (g is None and (exp is None or exp == 0)) or (g is not None and exp is not None and abs(g - exp) <= TOL)
            ok += good
            bad += not good
            label = f["dimension"] + "=" + (",".join(f["values"]) if "values" in f else (">=" + str(f["min"]) if "min" in f else "<=" + str(f["max"])))
            print(f"{'OK  ' if good else 'DIFF'} {metric:24s} only {label:28s} portal={g} database={exp}")

    # ---------------- year on year: a KPI filtered to the latest batch must carry the previous batch's number
    batches = sorted({int(x["batch_year"]) for x in students if x["batch_year"]})
    if len(batches) >= 2:
        latest, prev = batches[-1], batches[-2]
        if prev == latest - 1:
            for m in catalog["metrics"]:
                if "NONE" not in m["dimensions"] or "BATCH" not in m["dimensions"] or m["key"] not in M or "BATCH" not in M[m["key"]][1]:
                    continue
                spec = {"title": "yoy", "widgets": [{"title": m["key"], "type": "KPI", "metric": m["key"], "dimension": "NONE", "batchYear": latest, "size": "sm"}]}
                w = call("POST", "/api/v1/cxo/dashboards/run", {"spec": spec}, tok)["data"][0]
                exp = expected(m["key"], "BATCH").get(str(prev))
                if exp is None and m["unit"] == "COUNT":
                    exp = 0.0
                g = w.get("previous")
                good = w.get("previousLabel") == f"batch {prev}" and ((g is None and exp is None) or (g is not None and exp is not None and abs(g - exp) <= TOL))
                ok += good
                bad += not good
                print(f"{'OK  ' if good else 'DIFF'} {m['key']:24s} vs batch {prev}  portal={g} database={exp}")
    print(f"\n{ok}/{ok + bad} metric x dimension checks match the database")
    sys.exit(0 if bad == 0 else 1)


if __name__ == "__main__":
    main()
