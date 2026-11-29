def generate(rng, h):
    B = 10**4
    tests = [h.case([0], [0]), h.case([B], [B]), h.case([1, 2, 3, 4, 5], [3, 4, 5, 1, 2]), h.case([2, 3, 4], [3, 4, 3]),
             h.case([1, 1, 1], [1, 1, 1]), h.case([0, 0, 1], [0, 1, 0]), h.case([5, 0, 0], [1, 2, 2]), h.case([0, 0, 5], [2, 2, 1]),
             h.case([3, 1, 1], [1, 2, 2]), h.case([B, 0], [0, B]), h.case([0, B], [B, 0]), h.case([1, 2], [2, 2])]
    for _ in range(45):
        n = rng.randint(1, 10)
        hi = rng.choice([3, 6, 20])
        gas = h.ints(rng, n, 0, hi)
        cost = h.ints(rng, n, 0, hi)
        if rng.random() < 0.6:  # make the totals match or exceed often
            k = rng.randrange(n)
            gas[k] = min(hi * 2, gas[k] + max(0, sum(cost) - sum(gas)))
        tests.append(h.case(gas, cost))
    for _ in range(8):
        n = rng.randint(200, 20000)
        hi = rng.choice([10, 1000, B])
        gas = h.ints(rng, n, 0, hi)
        cost = h.ints(rng, n, 0, hi)
        d = sum(cost) - sum(gas) + rng.choice([0, 0, 1, -1])
        i = 0
        while d > 0:
            add = min(d, B - gas[i])
            gas[i] += add
            d -= add
            i += 1
        tests.append(h.case(gas, cost))
    N = 10**5
    gas, cost = [1] * N, [1] * N
    cost[N - 2], gas[N - 1] = 2, 2  # only the last station works; every other start fails at station n - 2
    tests.append(h.stress(h.case(gas, cost)))
    gas, cost = [1] * N, [1] * N
    cost[N - 2] = 2  # one unit short: impossible, and every start drives almost all the way
    tests.append(h.stress(h.case(gas, cost)))
    gas = h.ints(rng, N, 0, 9)
    cost = h.ints(rng, N, 0, 9)
    d = sum(cost) - sum(gas)
    i = N - 1
    while d > 0:
        add = min(d, 9 - gas[i])
        gas[i] += add
        d -= add
        i -= 1
    tests.append(h.stress(h.case(gas, cost)))
    return tests
