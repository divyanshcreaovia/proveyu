def solve(intervals):
    v = sorted(intervals)
    n = len(v)
    dp = [1] * n  # the most non-overlapping intervals in a chain that ends with v[i]
    for i in range(n):
        for j in range(i):
            if v[j][1] <= v[i][0] and dp[j] + 1 > dp[i]:
                dp[i] = dp[j] + 1
    return n - max(dp)
