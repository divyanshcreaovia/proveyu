def solve(nums, x):
    def lower(t):
        lo, hi = 0, len(nums)
        while lo < hi:
            mid = (lo + hi) // 2
            if nums[mid] < t:
                lo = mid + 1
            else:
                hi = mid
        return lo

    a = lower(x)
    if a == len(nums) or nums[a] != x:
        return [-1, -1]
    return [a, lower(x + 1) - 1]
