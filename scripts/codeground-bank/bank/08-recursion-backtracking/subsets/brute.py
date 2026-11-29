from itertools import combinations


def solve(nums):
    out = []
    for k in range(1, len(nums) + 1):
        for c in combinations(nums, k):
            out.append(sorted(c))
    return sorted(out)
