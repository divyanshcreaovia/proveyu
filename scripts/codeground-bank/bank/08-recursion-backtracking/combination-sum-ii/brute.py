from itertools import combinations


def solve(candidates, target):
    seen = set()
    for k in range(1, len(candidates) + 1):
        for c in combinations(candidates, k):
            if sum(c) == target:
                seen.add(tuple(sorted(c)))
    return sorted(list(t) for t in seen)
