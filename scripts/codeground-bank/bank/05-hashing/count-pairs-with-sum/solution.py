def solve(nums, target):
    seen = {}
    total = 0
    for v in nums:
        total += seen.get(target - v, 0)
        seen[v] = seen.get(v, 0) + 1
    return total
