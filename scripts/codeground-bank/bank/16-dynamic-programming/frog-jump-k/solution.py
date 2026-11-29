def solve(heights, k):
    n = len(heights)
    dp = [0] * n
    for i in range(1, n):
        lo = max(0, i - k)
        hi = heights[i]
        dp[i] = min([d + abs(hi - x) for d, x in zip(dp[lo:i], heights[lo:i])])
    return dp[-1]
