def solve(arrival, departure):
    best = 0
    for t in range(2360):
        best = max(best, sum(1 for a, d in zip(arrival, departure) if a <= t <= d))
    return best
