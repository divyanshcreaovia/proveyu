def solve(prices):
    # try every set of (buy day, sell day) trades that do not overlap, by recursion over the days
    from functools import lru_cache
    n = len(prices)

    @lru_cache(None)
    def best(i, holding):
        if i == n:
            return 0
        skip = best(i + 1, holding)
        if holding:
            return max(skip, prices[i] + best(i + 1, False))
        return max(skip, -prices[i] + best(i + 1, True))

    for i in range(n - 1, -1, -1):  # fill the cache from the end so the recursion stays shallow
        best(i, False)
        best(i, True)
    return best(0, False)
