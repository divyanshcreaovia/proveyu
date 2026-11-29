def solve(fruits):
    n = len(fruits)
    best = 0
    for i in range(n):
        seen = set()
        for j in range(i, n):
            seen.add(fruits[j])
            if len(seen) > 2:
                break
            best = max(best, j - i + 1)
    return best
