from collections import Counter


def solve(nums, k):
    cnt = Counter(nums)
    items = sorted(cnt.items(), key=lambda p: (-p[1], p[0]))
    return [v for v, _ in items[:k]]
