def solve(s, t):
    m = len(t)
    cap = 1 << 31  # the answer is below 2^31; capping helps only parts that do not count (exact counts stay small)
    where = {}
    for j in range(m - 1, -1, -1):
        where.setdefault(t[j], []).append(j)
    dp = [1] + [0] * m  # dp[j] = ways to form t[:j] from the letters of s seen so far
    for c in s:
        for j in where.get(c, ()):
            v = dp[j] + dp[j + 1]
            dp[j + 1] = v if v < cap else cap
    return dp[m]
