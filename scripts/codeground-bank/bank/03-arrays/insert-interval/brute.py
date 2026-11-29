def solve(intervals, newInterval):
    # mark every covered point and every covered point pair, then read the runs back
    top = max([newInterval[1]] + [r[1] for r in intervals])
    cover = [False] * (top + 2)
    for s, e in intervals + [newInterval]:
        for p in range(s, e + 1):
            cover[p] = True
    # two consecutive covered points belong to the same result only if some interval spans both
    joined = [False] * (top + 1)
    for s, e in intervals + [newInterval]:
        for p in range(s, e):
            joined[p] = True
    out, p = [], 0
    while p <= top:
        if cover[p]:
            q = p
            while q < top and joined[q]:
                q += 1
            out.append([p, q])
            p = q + 1
        else:
            p += 1
    return out
