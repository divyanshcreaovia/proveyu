def solve(nums):
    for v in nums:
        if nums.count(v) == 1:
            return v
