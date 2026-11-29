from itertools import combinations


def solve(nums):
    seen = set()
    for k in range(1, len(nums) + 1):
        for c in combinations(nums, k):
            seen.add(tuple(sorted(c)))
    return sorted(list(t) for t in seen)
