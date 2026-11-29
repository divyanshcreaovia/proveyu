def solve(weights, values, capacity):
    best = {}
    for w, v in zip(weights, values):
        if w <= capacity and v > best.get(w, 0):
            best[w] = v
    dp = [0] * (capacity + 1)
    for w in sorted(best):
        v = best[w]
        for c in range(w, capacity + 1):
            t = dp[c - w] + v
            if t > dp[c]:
                dp[c] = t
    return dp[capacity]
