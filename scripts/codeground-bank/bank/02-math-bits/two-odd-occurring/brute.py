def solve(nums):
    return sorted(v for v in nums if nums.count(v) == 1)
