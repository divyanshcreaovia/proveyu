from collections import Counter


def solve(nums):
    return sorted(v for v, c in Counter(nums).items() if c == 2)
