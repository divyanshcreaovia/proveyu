def solve(nums):
    out = [0] * len(nums)
    p, q = 0, 1
    for x in nums:
        if x > 0:
            out[p] = x
            p += 2
        else:
            out[q] = x
            q += 2
    return out
