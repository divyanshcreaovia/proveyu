from collections import Counter


def solve(nums):
    c = Counter(nums)
    n = len(nums)
    return [next(v for v in c if c[v] == 2), next(v for v in range(1, n + 1) if c[v] == 0)]
