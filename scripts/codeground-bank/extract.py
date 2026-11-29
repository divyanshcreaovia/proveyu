#!/usr/bin/env python3
"""
One-time import: splits questions/all-questions-consolidated.json into bank/<NN-topic>/<problem>/problem.json, in roadmap order.
Small given hidden tests are kept (their expected outputs are re-checked by the build); the very large ones are left out, the
generators make the stress tests instead. Existing problem folders are never overwritten (use --overwrite to redo problem.json).

    python3 scripts/codeground-bank/extract.py questions/all-questions-consolidated.json
"""
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
BANK = os.path.join(HERE, "bank")

# Roadmap: each topic builds on the ones before it.
ROADMAP = ["basics", "math-bits", "arrays", "strings", "hashing", "sliding-window-two-pointers", "searching-sorting",
           "recursion-backtracking", "linked-list", "stack-queue", "trees", "heap-priority-queue", "tries", "greedy", "graphs",
           "dynamic-programming"]
KEEP_GIVEN = 20_000  # bytes: given hidden tests up to this size are kept


def main():
    src = sys.argv[1]
    overwrite = "--overwrite" in sys.argv
    data = json.load(open(src, encoding="utf-8"))
    by_key = {t["key"]: t for t in data["topics"]}
    missing = set(by_key) - set(ROADMAP)
    if missing:
        raise SystemExit("topics not in ROADMAP: %s" % missing)
    for n, tkey in enumerate(ROADMAP, 1):
        t = by_key[tkey]
        tdir = os.path.join(BANK, "%02d-%s" % (n, tkey))
        os.makedirs(tdir, exist_ok=True)
        tj = os.path.join(tdir, "topic.json")
        if overwrite or not os.path.exists(tj):
            json.dump(dict(key=tkey, title=t["title"], summary=t["summary"], order=n), open(tj, "w", encoding="utf-8"), indent=1,
                      ensure_ascii=False)
        gj = os.path.join(tdir, "guide.original.json")
        if not os.path.exists(gj):
            json.dump(t.get("guide") or [], open(gj, "w", encoding="utf-8"), indent=1, ensure_ascii=False)
        for i, p in enumerate(t["problems"], 1):
            pdir = os.path.join(tdir, p["key"])
            os.makedirs(pdir, exist_ok=True)
            pj = os.path.join(pdir, "problem.json")
            if os.path.exists(pj) and not overwrite:
                continue
            cycle = "readCycleList" in (p.get("starters") or {}).get("javascript", "")
            given = [dict(input=h["input"], output=h["output"]) for h in p.get("hiddenTests") or []
                     if len(h["input"]) + len(h["output"]) <= KEEP_GIVEN]
            out = dict(key=p["key"], order=i, title=p["title"], difficulty=p["difficulty"], statement=p["statement"],
                       inputFormat=p.get("inputFormat") or [], hint=p.get("hint") or "", note=p.get("note"), pattern=None,
                       args=p["args"], returnType=p["returnType"], cycle=cycle, answerOrder=None, timeLimitMs=1000,
                       tests=[dict(input=c["input"], output=c["output"]) for c in p["tests"]], hiddenTests=given)
            json.dump(out, open(pj, "w", encoding="utf-8"), indent=1, ensure_ascii=False)
        print("%02d %-28s %3d problems" % (n, tkey, len(t["problems"])))


if __name__ == "__main__":
    main()
