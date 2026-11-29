def solve(n, m):
    lo, hi = 1, m
    while lo <= hi:
        x = (lo + hi) // 2
        p = 1
        for _ in range(n):
            p *= x
            if p > m:
                break
        if p == m:
            return x
        if p < m:
            lo = x + 1
        else:
            hi = x - 1
    return -1
