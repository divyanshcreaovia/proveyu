def solve(intervals):
    cur = [list(v) for v in intervals]
    changed = True
    while changed:
        changed = False
        for i in range(len(cur)):
            for j in range(i + 1, len(cur)):
                a, b = cur[i], cur[j]
                if a[0] <= b[1] and b[0] <= a[1]:
                    cur[i] = [min(a[0], b[0]), max(a[1], b[1])]
                    del cur[j]
                    changed = True
                    break
            if changed:
                break
    return sorted(cur)
