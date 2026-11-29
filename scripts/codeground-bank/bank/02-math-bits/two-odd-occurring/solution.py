def solve(nums):
    d = 0
    for v in nums:
        d ^= v
    low = d & -d
    x = 0
    for v in nums:
        if v & low:
            x ^= v
    y = d ^ x
    return [min(x, y), max(x, y)]
