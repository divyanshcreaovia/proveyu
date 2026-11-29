def solve(nums):
    values = set(nums)
    best = 0
    for v in values:
        if v - 1 not in values:
            w = v
            while w + 1 in values:
                w += 1
            best = max(best, w - v + 1)
    return best
