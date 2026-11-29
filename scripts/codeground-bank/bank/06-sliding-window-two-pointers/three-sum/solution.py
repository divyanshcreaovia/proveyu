def solve(nums):
    cnt = {}
    for x in nums:
        cnt[x] = cnt.get(x, 0) + 1
    u = sorted(cnt)
    out = []
    if cnt.get(0, 0) >= 3:
        out.append([0, 0, 0])
    for a in u:
        if a != 0 and cnt[a] >= 2 and -2 * a in cnt:
            out.append(sorted([a, a, -2 * a]))
    for i, a in enumerate(u):
        if a >= 0:
            break
        for k in range(i + 1, len(u)):
            b = u[k]
            c = -a - b
            if c <= b:
                break
            if c in cnt:
                out.append([a, b, c])
    out.sort()
    return out
