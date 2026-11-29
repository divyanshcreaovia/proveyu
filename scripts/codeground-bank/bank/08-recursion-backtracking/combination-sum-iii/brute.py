from itertools import combinations


def solve(k, n):
    return sorted(list(c) for c in combinations(range(1, 10), k) if sum(c) == n)
