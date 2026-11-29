def solve(prices):
    n = len(prices)
    # f[i]: best profit from day i on, with no share and allowed to buy on day i.
    # Either skip day i, or buy on day i, sell on some day j > i and be free again on day j + 2.
    f = [0] * (n + 2)
    for i in range(n - 1, -1, -1):
        best = f[i + 1]
        for j in range(i + 1, n):
            best = max(best, prices[j] - prices[i] + f[j + 2] if j + 2 <= n else prices[j] - prices[i])
        f[i] = best
    return f[0]
