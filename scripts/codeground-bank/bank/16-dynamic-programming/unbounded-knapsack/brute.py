def solve(weights, values, capacity):
    # best[i][c]: items 0..i-1 only, weight at most c; try every number of copies k of item i-1
    best = [0] * (capacity + 1)
    for w, v in zip(weights, values):
        nxt = []
        for c in range(capacity + 1):
            nxt.append(max(best[c - k * w] + k * v for k in range(c // w + 1)))
        best = nxt
    return best[capacity]
