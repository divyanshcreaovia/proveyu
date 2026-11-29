def solve(n, prerequisites):
    # repeatedly take any course whose prerequisites are all taken
    taken = [False] * n
    progress = True
    while progress:
        progress = False
        for c in range(n):
            if not taken[c] and all(taken[b] for a, b in prerequisites if a == c):
                taken[c] = True
                progress = True
    return all(taken)
