def solve(s, t):
    # the textbook table with exact (unbounded) integers: ways[i][j] = ways to form t[:j] from s[:i]
    n, m = len(s), len(t)
    prev = [1] + [0] * m
    for i in range(1, n + 1):
        c = s[i - 1]
        prev = [1] + [prev[j] + (prev[j - 1] if c == t[j - 1] else 0) for j in range(1, m + 1)]
    return prev[m]
