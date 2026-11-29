def solve(nums, k):
    n = len(nums)
    best = 0
    for i in range(n):
        zeros = 0
        for j in range(i, n):
            zeros += nums[j] == 0
            if zeros <= k:
                best = max(best, j - i + 1)
    return best
