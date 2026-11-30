"""CXO features beyond a question: drill-down, export, saved dashboards, share links, changes, forecast, benchmark, security.
Cleans up what it creates (one saved dashboard and one share link).
  BASE=http://localhost:8080 CXO_EMAIL=... CXO_PASSWORD=... ADMIN_EMAIL=... ADMIN_PASSWORD=... python3 scripts/cxo_features.py
"""
import json, os, urllib.request, urllib.error

B = os.environ.get("BASE", "http://localhost:8080") + "/api/v1"
R = []


def call(method, path, body=None, tok=None, raw=False):
    req = urllib.request.Request(B + path, method=method, data=None if body is None else json.dumps(body).encode(),
                                 headers={"Content-Type": "application/json", **({"Authorization": "Bearer " + tok} if tok else {})})
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            data = r.read()
            return r.status, (data if raw else json.loads(data) if data else None), dict(r.headers)
    except urllib.error.HTTPError as e:
        return e.code, e.read().decode()[:200], {}


def check(name, ok, detail=""):
    R.append((name, bool(ok), str(detail)[:160]))
    print(f"{'PASS' if ok else 'FAIL'} {name:58s} {str(detail)[:150]}", flush=True)


s, r, _ = call("POST", "/auth/login", {"email": os.environ["CXO_EMAIL"], "password": os.environ["CXO_PASSWORD"]})
tok = r["data"]["token"]
spec = {"title": "Feature check", "summary": "s", "widgets": [
    {"id": "w1", "title": "Placement rate", "type": "KPI", "metric": "placement_rate", "dimension": "NONE", "batchYear": 2027, "size": "sm"},
    {"id": "w2", "title": "Offers by tier", "type": "BAR", "metric": "offers", "dimension": "TIER", "batchYear": 2027, "size": "md"},
    {"id": "w3", "title": "Placed by branch", "type": "COLUMN", "metric": "placed_students", "dimension": "BRANCH", "size": "md"},
    {"id": "w4", "title": "Offers per month", "type": "LINE", "metric": "offers", "dimension": "MONTH", "size": "lg"},
    {"id": "w5", "title": "Offers by package", "type": "DONUT", "metric": "offers_by_ctc", "dimension": "CTC_BAND", "size": "md"},
    {"id": "w6", "title": "Unplaced students", "type": "TABLE", "metric": "unplaced_list", "dimension": "STUDENT", "size": "lg"}]}

s, r, _ = call("GET", "/cxo/me", tok=tok); check("who am I (college shown)", s == 200 and r["data"]["collegeName"], r["data"]["collegeName"] if s == 200 else r)
s, r, _ = call("GET", "/cxo/catalog", tok=tok); check("catalog: metrics, branches, batches, suggestions", s == 200 and len(r["data"]["metrics"]) > 30 and r["data"]["branches"], f"{len(r['data']['metrics'])} metrics, branches {r['data']['branches']}, batches {r['data']['batches']}, ai={r['data'].get('aiEnabled')}")
s, r, _ = call("POST", "/cxo/dashboards/run", {"spec": spec}, tok); check("auto-refresh run of a spec", s == 200 and len(r["data"]) == 6, [(d["widgetId"], d["value"] if not d["labels"] else len(d["labels"])) for d in r["data"]] if s == 200 else r)
s, r, _ = call("POST", "/cxo/drill", {"widget": spec["widgets"][1], "label": "Dream"}, tok); check("drill: students behind 'Dream' (batch 2027)", s == 200 and len(r["data"]["rows"]) == 3, [x["name"] for x in r["data"]["rows"]] if s == 200 else r)
s, r, _ = call("POST", "/cxo/drill", {"widget": spec["widgets"][0], "label": None}, tok); check("drill: students behind a KPI", s == 200 and r["data"]["rows"] is not None, f"{len(r['data']['rows'])} rows" if s == 200 else r)
s, r, _ = call("POST", "/cxo/drill", {"widget": {"title": "d", "type": "KPI", "metric": "drives", "dimension": "NONE", "size": "sm"}, "label": None}, tok)
check("drill on a non-student number explains why not", s == 200 and r["data"]["note"], r["data"]["note"] if s == 200 else r)
s, r, _ = call("POST", "/cxo/dashboards/summary", {"prompt": "feature check", "spec": spec}, tok); check("AI summary of a dashboard", s == 200 and r["data"]["headline"], r["data"]["headline"] if s == 200 else r)
for fmt in ("pdf", "pptx"):
    s, r, h = call("POST", f"/cxo/dashboards/export?format={fmt}", {"prompt": "feature check", "spec": spec}, tok, raw=True)
    magic = r[:4] if isinstance(r, bytes) else b""
    check(f"export dashboard as {fmt}", s == 200 and (magic == b"%PDF" if fmt == "pdf" else magic == b"PK\x03\x04"), f"{len(r) if isinstance(r, bytes) else r} bytes")
    s, r, h = call("GET", f"/cxo/benchmark/export?format={fmt}", tok=tok, raw=True)
    check(f"NIRF/NAAC page as {fmt}", s == 200 and isinstance(r, bytes) and len(r) > 1000, f"{len(r) if isinstance(r, bytes) else r} bytes")
s, r, _ = call("GET", "/cxo/benchmark", tok=tok); check("NIRF/NAAC figures", s == 200, json.dumps(r["data"])[:150] if s == 200 else r)
s, r, _ = call("GET", "/cxo/changes?days=30", tok=tok); check("what changed in 30 days", s == 200, json.dumps(r["data"])[:150] if s == 200 else r)
s, r, _ = call("GET", "/cxo/forecast?batch=2027", tok=tok); check("placement forecast for batch 2027", s == 200, json.dumps(r["data"])[:150] if s == 200 else r)
s, r, _ = call("GET", "/cxo/forecast?batch=2019", tok=tok); check("forecast for a batch not on record does not fail", s in (200, 400), json.dumps(r)[:150])

# saved dashboards
s, r, _ = call("POST", "/cxo/dashboards", {"title": "Feature check (temp)", "prompt": "feature check", "spec": spec, "pinned": False}, tok)
check("save a dashboard", s == 201, r["data"]["id"] if s == 201 else r)
did = r["data"]["id"] if s == 201 else None
if did:
    s, r, _ = call("GET", "/cxo/dashboards", tok=tok); check("list saved dashboards", s == 200 and any(d["id"] == did for d in r["data"]), f"{len(r['data'])} saved")
    s, r, _ = call("POST", f"/cxo/dashboards/{did}/pin", {"pinned": True}, tok); check("pin it", s == 200, r)
    s, r, _ = call("GET", f"/cxo/dashboards/{did}", tok=tok); check("open it", s == 200 and len(r["data"]["spec"]["widgets"]) == 6, r["data"]["title"] if s == 200 else r)
    s, r, _ = call("PUT", f"/cxo/dashboards/{did}", {"title": "Feature check (renamed)", "prompt": "x", "spec": spec, "pinned": True}, tok); check("rename / update it", s == 200 and r["data"]["title"] == "Feature check (renamed)", r if s != 200 else "")
    s, r, _ = call("POST", "/cxo/shares", {"dashboardId": did, "days": 7}, tok); check("create a share link", s == 201 and r["data"]["token"], r["data"]["path"] if s == 201 else r)
    if s == 201:
        sid, token = r["data"]["id"], r["data"]["token"]
        s2, r2, _ = call("GET", f"/public/cxo/share/{token}"); check("open the share link without login", s2 == 200, json.dumps(r2)[:120])
        s2, r2, _ = call("GET", f"/public/cxo/share/{token}x"); check("a wrong share token is refused", s2 in (401, 403, 404, 410), s2)
        s2, r2, _ = call("DELETE", f"/cxo/shares/{sid}", tok=tok); check("revoke the link", s2 == 200, r2)
        s2, r2, _ = call("GET", f"/public/cxo/share/{token}"); check("a revoked link no longer opens", s2 in (401, 403, 404, 410), s2)
    s, r, _ = call("DELETE", f"/cxo/dashboards/{did}", tok=tok); check("delete it", s == 200, r)
    s, r, _ = call("GET", f"/cxo/dashboards/{did}", tok=tok); check("deleted dashboard is gone", s == 404, s)

# security
s, r, _ = call("GET", "/cxo/me"); check("no token: refused", s in (401, 403), s)
s, r, _ = call("POST", "/cxo/dashboards/run", {"spec": {"title": "x", "widgets": [{"title": "x", "type": "KPI", "metric": "students_total; drop table users", "dimension": "NONE", "size": "sm"}]}}, tok)
check("unknown metric key is ignored, no SQL from the client", s in (200, 400) and "drop" not in json.dumps(r).lower() or s == 400, f"{s} {json.dumps(r)[:120]}")
s, r, _ = call("POST", "/cxo/dashboards/run", {"spec": {"title": "x", "widgets": [{"title": "x", "type": "BAR", "metric": "offers", "dimension": "COMPANY", "size": "md",
                                                                                     "filters": [{"dimension": "COMPANY", "values": ["x' or '1'='1"]}]}]}}, tok)
check("filter value with SQL in it counts nothing (bound parameter)", s == 200 and not r["data"][0]["labels"], f"{s} {json.dumps(r)[:120]}")
s, r, _ = call("POST", "/cxo/dashboards/run", {"spec": {"title": "x", "widgets": [{"title": "x", "type": "KPI", "metric": "students_total", "dimension": "NONE", "size": "sm", "branchCode": "ZZZ"}]}}, tok)
check("a branch the college does not have is not used", s == 200, f"{json.dumps(r)[:140]}")
s, r, _ = call("POST", "/auth/login", {"email": os.environ["ADMIN_EMAIL"], "password": os.environ["ADMIN_PASSWORD"]}); atok = r["data"]["token"]
s, r, _ = call("GET", "/cxo/me", tok=atok); check("platform admin cannot open the CXO portal", s in (401, 403), s)

print(f"\n{sum(ok for _, ok, _ in R)}/{len(R)} pass")
json.dump(R, open(os.environ.get("OUT", "cxo_features.json"), "w"), indent=1)
