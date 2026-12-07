#!/usr/bin/env python3
"""
Load, correctness and isolation test of the examination portal: two colleges (made by e2e_exam_scale_test.py) write a new exam round at the
same time, the way a real exam hall does it.

  python3 scripts/e2e_exam_load_test.py [http://localhost:8092] --colleges DIR_A DIR_B [--lead 5] [--write 300] [--workers 200] [--out DIR]

  1  every student of both colleges starts within seconds (start burst)
  2  for --write seconds every student autosaves about every 10 s (the test player saves 1 s after each change), some leave the test,
     the head and HOD boards of both colleges refresh every 5 s
  3  everybody submits within seconds (submit burst; grading happens here)
  4  checks: no failed request, every attempt submitted once, every score equals what that student answered, every student gets only
     their own attempt, college A's board never holds a student of college B (and the other way round), cross-college access refused

Latency per kind of request (p50 / p95 / p99 / max) and errors are written to DIR/load.json and DIR/load.md.
"""
import argparse, json, os, random, statistics, sys, threading, time
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone

ap = argparse.ArgumentParser()
ap.add_argument("base", nargs="?", default="http://localhost:8092")
ap.add_argument("--colleges", nargs="+", required=True, help="state dirs written by e2e_exam_scale_test.py")
ap.add_argument("--lead", type=float, default=5.0)
ap.add_argument("--write", type=int, default=300, help="seconds of writing between the two bursts")
ap.add_argument("--workers", type=int, default=200)
ap.add_argument("--out", default=os.path.expanduser("~/proveyu-test-stack/live/load"))
a = ap.parse_args()
sys.argv = [sys.argv[0], a.base, "--out", a.out]
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import e2e_exam_live_test as T  # noqa: E402  (call, D, login, chk, paper_json, answers_for, iso, SUBJECT, PROCTOR)

random.seed(11)
lat = defaultdict(list)
errors = defaultdict(int)
lk = threading.Lock()


def timed(kind, method, path, body=None, token=None, **kw):
    t0 = time.time()
    s, r = T.call(method, path, body, token, **kw)
    with lk:
        lat[kind].append((time.time() - t0) * 1000)
        if s == 0 or s >= 500 or (s >= 400 and kind not in ("cross-college",)):
            errors[f"{kind} {s}"] += 1
    return s, r


def prepare(dirn, tag):
    st = json.load(open(os.path.join(dirn, "state.json")))
    dom = st["domain"]
    tok = {"head": T.login(f"exam.head@{dom}", st["staffPass"]), "coord": T.login(f"exam.coordinator@{dom}", st["staffPass"]), "hod": T.login(f"hod.cse@{dom}", st["staffPass"])}
    start = datetime.now(timezone.utc) + timedelta(minutes=a.lead)
    end = start + timedelta(minutes=a.lead + a.write / 60 + 10)
    cid = T.D(T.call("POST", "/api/v1/exam/cycles", {"name": f"Load test {tag} {time.strftime('%H%M%S')}", "kind": "OTHER", "academicYear": "2026-27"}, tok["head"]), "cycle")["id"]
    tests = {}
    for c, (code, name) in T.SUBJECT.items():
        pr = T.PROCTOR[c]
        body = {"subjectId": st["subjects"][c], "startsAt": T.iso(start), "endsAt": T.iso(end), "audience": [{"branchId": st["depts"][c], "batchYear": st["year"], "sectionIds": []}],
                "proctoring": {"camera": pr[0], "voice": pr[1], "tabSwitch": pr[2], "screen": pr[3], "fullscreen": pr[4], "maxTabWarnings": 5 if pr[2] else None, "maxAiWarnings": pr[6]}}
        pid = T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/papers", body, tok["head"]), "paper")["id"]
        teacher = T.login(f"teacher.{c.lower()}@{dom}", st["staffPass"])
        T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/upload", token=teacher, files={"file": (c + ".json", T.paper_json(f"{name} load test", int(a.write / 60) + 15), "application/json")}), "upload")
        T.D(T.call("POST", f"/api/v1/exam/papers/{pid}/approve", token=tok["coord"]), "approve")
    T.D(T.call("POST", f"/api/v1/exam/cycles/{cid}/publish", token=tok["coord"]), "publish")
    det = T.D(T.call("GET", f"/api/v1/exam/cycles/{cid}", token=tok["head"]), "detail")
    by_code = {p["subjectCode"]: p for p in det["papers"]}
    for c, (code, _) in T.SUBJECT.items():
        tests[c] = (by_code[code]["id"], by_code[code]["testId"])
    students = st["students"]
    with ThreadPoolExecutor(32) as ex:
        for s, t in zip(students, ex.map(lambda s: T.login(s["email"], st["studentPass"]), students)):
            s["token"], s["college"], s["k"] = t, tag, random.randint(0, 4)
    T.chk(f"[{tag}] {len(students)} students signed in", all(s["token"] for s in students))
    return {"tag": tag, "st": st, "tok": tok, "cycle": cid, "tests": tests, "students": students, "start": start}


def main():
    os.makedirs(a.out, exist_ok=True)
    cols = [prepare(d, chr(65 + i)) for i, d in enumerate(a.colleges)]
    everyone = [s for c in cols for s in c["students"]]
    print(f"== {len(everyone)} students in {len(cols)} colleges; exam starts at {cols[0]['start']:%H:%M:%S} UTC ==", flush=True)
    T.wait_until(T.iso(max(c["start"] for c in cols)), "the start")
    time.sleep(2)
    col_of = {c["tag"]: c for c in cols}
    pool = ThreadPoolExecutor(a.workers)

    # 1 -------- start burst
    def start(s):
        c = col_of[s["college"]]
        r = timed("start", "POST", f"/api/v1/college/student/prep/tests/{c['tests'][s['branch']][1]}/start", token=s["token"])
        if r[0] == 200:
            s["attempt"] = r[1]["data"]["attemptId"]
            timed("open attempt", "GET", f"/api/v1/college/student/prep/attempts/{s['attempt']}", token=s["token"])
    t0 = time.time()
    list(pool.map(start, everyone))
    burst_start = time.time() - t0
    T.chk(f"start burst: all {len(everyone)} attempts open (took {burst_start:.1f} s)", all(s.get("attempt") for s in everyone), sum(1 for s in everyone if not s.get("attempt")))

    # 2 -------- writing: autosaves, some leave the test, boards refresh
    stop = time.time() + a.write
    leak = []

    def writer(s):
        base = f"/api/v1/college/student/prep/attempts/{s['attempt']}"
        while time.time() < stop:
            time.sleep(random.uniform(6, 14))
            if time.time() >= stop:
                break
            q = random.randint(1, 4)
            timed("autosave", "PUT", base + "/answers", {f"q{q}": {"option": random.randint(0, 3)}}, s["token"])
            if random.random() < 0.01:
                timed("proctor event", "POST", base + "/proctor", token=s["token"], fields={"kind": "TAB_HIDDEN"})

    def board(c, who):
        foreign = {s["attempt"] for o in cols if o is not c for s in o["students"] if s.get("attempt")}
        while time.time() < stop:
            s, r = timed("board (" + who + ")", "GET", "/api/v1/exam/live/board?cells=true", token=c["tok"][who])
            if s == 200:
                cells = r["data"]["cells"] or []
                bad = [x for x in cells if x.get("a") in foreign]
                if bad or r["data"]["total"] != (len(c["students"]) if who == "head" else len(c["students"]) // 5):
                    leak.append((c["tag"], who, len(bad), r["data"]["total"]))
            time.sleep(5)
    wpool = ThreadPoolExecutor(len(everyone) + 10)
    futs = [wpool.submit(writer, s) for s in everyone] + [wpool.submit(board, c, w) for c in cols for w in ("head", "hod")]
    # cross-college attempts while everyone writes
    A, B = cols[0], cols[-1]
    if A is not B:
        for s in random.sample(A["students"], 30):
            o = random.choice(B["students"])
            if timed("cross-college", "POST", f"/api/v1/college/student/prep/tests/{B['tests'][o['branch']][1]}/start", token=s["token"])[0] not in (403, 404):
                leak.append(("cross start", s["email"]))
            if timed("cross-college", "GET", f"/api/v1/college/student/prep/attempts/{o['attempt']}", token=s["token"])[0] not in (403, 404):
                leak.append(("cross attempt", s["email"]))
        if timed("cross-college", "GET", f"/api/v1/exam/papers/{B['tests']['CSE'][0]}/monitor", token=A["tok"]["head"])[0] not in (403, 404):
            leak.append(("cross monitor",))
    for f in futs:
        f.result()
    wpool.shutdown()
    T.chk("isolation under load: no board ever held a student of the other college, totals always right", not leak, leak[:5])

    # 3 -------- submit burst with the final answers (k correct of 4, no written answer, so the score is exactly 2k)
    def submit(s):
        r = timed("submit", "POST", f"/api/v1/college/student/prep/attempts/{s['attempt']}/submit", T.answers_for(s["k"], text=False), s["token"])
        s["submitted"] = r[0] == 200
    t0 = time.time()
    list(pool.map(submit, everyone))
    burst_submit = time.time() - t0
    T.chk(f"submit burst: all {len(everyone)} submitted (took {burst_submit:.1f} s)", all(s.get("submitted") for s in everyone), sum(1 for s in everyone if not s.get("submitted")))

    # 4 -------- correctness: every score, every attempt belongs to its student
    wrong, notown = [], []
    for c in cols:
        for code, (pid, tid) in c["tests"].items():
            rows = {r["attemptId"]: r for r in T.D(T.call("GET", f"/api/v1/exam/papers/{pid}/monitor", token=c["tok"]["head"]), "monitor")["rows"] if r.get("attemptId")}
            for s in c["students"]:
                if s["branch"] != code:
                    continue
                r = rows.get(s["attempt"])
                if not r or r["status"] != "SUBMITTED" or float(r["score"]) != 2 * s["k"]:
                    wrong.append((s["email"], r and r["status"], r and r["score"], 2 * s["k"]))
    T.chk(f"every one of the {len(everyone)} scores equals what the student answered", not wrong, wrong[:5])

    def own(s):
        r = T.call("GET", f"/api/v1/college/student/prep/attempts/{s['attempt']}/result", token=s["token"])
        if r[0] != 200 or r[1]["data"]["attemptId"] != s["attempt"]:
            notown.append(s["email"])
    list(pool.map(own, everyone))
    T.chk("every student opens only their own attempt", not notown, notown[:5])
    seen = defaultdict(int)
    for s in everyone:
        seen[s["attempt"]] += 1
    T.chk("no attempt shared by two students", max(seen.values()) == 1)

    q = lambda v, p: sorted(v)[min(len(v) - 1, int(len(v) * p))]
    rows = [(k, len(v), statistics.median(v), q(v, .95), q(v, .99), max(v)) for k, v in sorted(lat.items())]
    md = [f"# Load test: {len(everyone)} students in {len(cols)} colleges at once", "", f"Start burst {burst_start:.1f} s, submit burst {burst_submit:.1f} s, {a.workers} parallel requests in the bursts, {len(everyone)} writers between them.", "",
          "| Request | Count | p50 ms | p95 ms | p99 ms | max ms |", "|---|---|---|---|---|---|"]
    md += [f"| {k} | {n} | {p50:.0f} | {p95:.0f} | {p99:.0f} | {mx:.0f} |" for k, n, p50, p95, p99, mx in rows]
    md += ["", "Errors: " + (", ".join(f"{k}: {v}" for k, v in errors.items()) if errors else "none")]
    open(os.path.join(a.out, "load.md"), "w").write("\n".join(md))
    json.dump({"latency": {k: {"n": n, "p50": p50, "p95": p95, "p99": p99, "max": mx} for k, n, p50, p95, p99, mx in rows}, "errors": errors}, open(os.path.join(a.out, "load.json"), "w"), indent=1)
    print("\n".join(md))
    T.chk("no request failed (5xx, network, or unexpected 4xx)", not errors, dict(errors))


if __name__ == "__main__":
    try:
        main()
    finally:
        T.write_report()
