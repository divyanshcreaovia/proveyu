from collections import Counter


def solve(nums):
    return next(v for v, k in Counter(nums).items() if k > 1)
