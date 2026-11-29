def solve(words):
    groups = {}
    for w in words:
        groups.setdefault("".join(sorted(w)), []).append(w)
    out = [sorted(g) for g in groups.values()]
    out.sort(key=lambda g: g[0])
    return out
