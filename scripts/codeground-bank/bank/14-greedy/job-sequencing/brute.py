def solve(jobs):
    # best[k] over subsets: a set is feasible iff, sorted by deadline, the i-th job (1-based) has deadline >= i
    from itertools import combinations
    n = len(jobs)
    if n <= 10:
        best = (0, 0)
        for mask in range(1 << n):
            ds = sorted(jobs[i][0] for i in range(n) if mask >> i & 1)
            if all(d >= i + 1 for i, d in enumerate(ds)):
                p = sum(jobs[i][1] for i in range(n) if mask >> i & 1)
                if p > best[1] or (p == best[1] and len(ds) > best[0]):
                    best = (len(ds), p)
        return list(best)
    # larger inputs: the classic O(n * D) slot schedule, highest profit first
    order = sorted(jobs, key=lambda j: -j[1])
    used = [False] * (n + 1)
    cnt = total = 0
    for d, p in order:
        t = min(d, n)
        while t > 0 and used[t]:
            t -= 1
        if t > 0:
            used[t] = True
            cnt += 1
            total += p
    return [cnt, total]
