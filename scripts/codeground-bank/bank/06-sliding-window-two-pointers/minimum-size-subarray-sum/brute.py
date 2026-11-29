def solve(target, nums):
    n = len(nums)
    best = 0
    for i in range(n):
        s = 0
        for j in range(i, n):
            s += nums[j]
            if s >= target and (best == 0 or j - i + 1 < best):
                best = j - i + 1
    return best
