def solve(nums):
    present = set(nums)
    best = 0
    for v in nums:
        length = 0
        while v + length in present:
            length += 1
        best = max(best, length)
    return best
