def solve(nums, k):
    first = {0: -1}
    s = best = 0
    for i, v in enumerate(nums):
        s += v
        j = first.get(s - k)
        if j is not None and i - j > best:
            best = i - j
        if s not in first:
            first[s] = i
    return best
