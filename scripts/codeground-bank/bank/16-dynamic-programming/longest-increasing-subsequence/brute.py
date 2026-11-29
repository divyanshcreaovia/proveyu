def solve(nums):
    # dp[i] = the longest increasing subsequence ending at i
    dp = []
    for i, x in enumerate(nums):
        dp.append(1 + max([dp[j] for j in range(i) if nums[j] < x] or [0]))
    return max(dp)
