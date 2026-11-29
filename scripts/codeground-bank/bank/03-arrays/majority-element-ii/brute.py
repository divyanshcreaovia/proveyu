def solve(nums):
    return sorted(v for v in set(nums) if nums.count(v) > len(nums) // 3)
