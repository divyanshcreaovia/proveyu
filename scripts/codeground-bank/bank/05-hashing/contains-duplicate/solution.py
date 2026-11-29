def solve(nums):
    seen = set()
    for v in nums:
        if v in seen:
            return True
        seen.add(v)
    return False
