def solve(weights, values, capacity):
    dp = [0] * (capacity + 1)  # dp[c]: best value with total weight <= c
    for w, v in zip(weights, values):
        if w > capacity:
            continue
        # taking the item at weight c uses dp[c - w] from before this item (the slice is copied first)
        dp[w:] = list(map(max, dp[w:], [x + v for x in dp[:capacity + 1 - w]]))
    return dp[capacity]
