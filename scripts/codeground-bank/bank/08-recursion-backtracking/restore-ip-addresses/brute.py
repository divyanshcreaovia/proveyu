from itertools import combinations


def solve(s):
    found = []
    for a, b, c in combinations(range(1, len(s)), 3):
        parts = [s[:a], s[a:b], s[b:c], s[c:]]
        if all(str(int(p)) == p and int(p) <= 255 for p in parts):
            found.append(".".join(parts))
    return sorted(found)
