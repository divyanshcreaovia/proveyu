from itertools import combinations


def solve(nums):
    found = set()
    for t in combinations(sorted(nums), 3):
        if t[0] + t[1] + t[2] == 0:
            found.add(t)
    return [list(t) for t in sorted(found)]
