from itertools import groupby


def solve(nums):
    out = []
    for _, g in groupby(nums):
        out += list(g)[:2]
    return out
