INT_MAX = 2 ** 31 - 1


def ways(coins, amount):
    dp = [0] * (amount + 1)
    dp[0] = 1
    for c in coins:
        for s in range(c, amount + 1):
            dp[s] += dp[s - c]
    return dp[amount]


def fitting(rng, n, amount, lo_coin, hi_coin, at_least=0):
    """n distinct coins from [lo_coin, hi_coin] whose answer fits in 32 bits (raise the smallest coin until it does)."""
    while True:
        coins = rng.sample(range(lo_coin, hi_coin + 1), n)
        w = ways(coins, amount)
        if at_least <= w <= INT_MAX:
            return coins
        if w > INT_MAX:
            lo_coin = min(lo_coin + max(1, lo_coin // 10), hi_coin - n + 1)
        else:
            lo_coin = max(1, lo_coin - max(1, lo_coin // 20))


def generate(rng, h):
    tests = [h.case([1], 0), h.case([7], 0), h.case([1], 5000), h.case([5000], 5000), h.case([5000], 4999),
             h.case([2], 3), h.case([1, 2, 5], 5), h.case([2, 5, 3, 6], 10), h.case([10], 10), h.case([3, 7], 1),
             h.case([1, 2], 500), h.case([1, 2, 3], 300), h.case([1, 2, 3, 4], 200), h.case([4999, 1], 5000),
             h.case(list(range(4701, 5001)), 5000), h.case(list(range(2, 61, 2)), 299)]
    for _ in range(30):
        n = rng.randint(1, 6)
        tests.append(h.case(rng.sample(range(1, rng.choice([10, 30, 100]) + 1), n), rng.randint(0, 60)))
    for _ in range(10):
        n = rng.randint(5, 40)
        amount = rng.randint(100, 600)
        tests.append(h.case(fitting(rng, n, amount, rng.randint(5, 60), 1000), amount))
    # the largest sizes with huge counts: the take-it-or-move-on recursion walks every combination
    tests.append(h.stress(h.case(fitting(rng, 300, 5000, 130, 5000, 10 ** 8), 5000)))
    tests.append(h.stress(h.case(fitting(rng, 300, 5000, 140, 5000, 10 ** 8), 4999)))
    tests.append(h.stress(h.case([4, 3, 2, 1], 4999)))
    # no combination, but the counts of the even sums along the way are astronomical
    tests.append(h.stress(h.case(list(range(600, 1, -2)), 4999)))
    return tests
