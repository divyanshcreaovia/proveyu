def solve(nums):
    pos = [x for x in nums if x > 0]
    neg = [x for x in nums if x < 0]
    out = []
    for a, b in zip(pos, neg):
        out += [a, b]
    return out
