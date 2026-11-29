from itertools import combinations


def solve(num, k):
    n = len(num)
    if n > 12:  # greedy one digit at a time (each step removes the first digit bigger than the next one)
        s = num
        for _ in range(k):
            i = 0
            while i + 1 < len(s) and s[i] <= s[i + 1]:
                i += 1
            s = s[:i] + s[i + 1:]
        return s.lstrip("0") or "0"
    best = None
    for keep in combinations(range(n), n - k):
        v = int("".join(num[i] for i in keep) or "0")
        if best is None or v < best:
            best = v
    return str(best)
