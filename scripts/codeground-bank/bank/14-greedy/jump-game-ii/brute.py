def solve(nums):
    n = len(nums)
    INF = float("inf")
    dp = [INF] * n
    dp[0] = 0
    for i in range(n):
        for j in range(i + 1, min(n - 1, i + nums[i]) + 1):
            dp[j] = min(dp[j], dp[i] + 1)
    return dp[n - 1]
