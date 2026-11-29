from itertools import permutations


def solve(nums):
    return sorted(list(p) for p in permutations(nums))
