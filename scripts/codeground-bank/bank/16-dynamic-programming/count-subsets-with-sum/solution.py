def solve(nums, target):
    dp = [0] * (target + 1)  # dp[s]: subsets of the numbers so far with sum s
    dp[0] = 1
    for x in nums:
        for s in range(target, x - 1, -1):
            dp[s] += dp[s - x]  # for x == 0 this doubles dp[s]: take the zero or not
    return dp[target]
