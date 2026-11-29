def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([5], 5), h.case([5], -5), h.case([0], 0), h.case([M] * 10, 10 * M), h.case([-M] * 10, -3 * M),
             h.case([1, -1] * 5, 0), h.case([1, 2, 3], 6), h.case([1, 2, 3], 1), h.case([1, 2, 3], 3), h.case([-5, 5, -5, 5], 5),
             h.case([2, 2, 2], 10 ** 9), h.case([-M, M], -10 ** 9)]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo = rng.choice([1, 3, 10, M])
        v = h.ints(rng, n, -lo, lo)
        i = rng.randrange(n)
        tests.append(h.case(v, rng.choice([sum(v[i:rng.randint(i, n - 1) + 1]), rng.randint(-2 * lo, 2 * lo)])))
    for _ in range(10):
        n = rng.randint(100, 1000)
        lo = rng.choice([1, 10, M])
        v = h.ints(rng, n, -lo, lo)
        i = rng.randrange(n)
        tests.append(h.case(v, sum(v[i:rng.randint(i, n - 1) + 1])))
    n = 100000
    v = h.ints(rng, n, -100, 100)
    tests.append(h.stress(h.case(v, sum(v[n // 3: n // 2]))))
    tests.append(h.stress(h.case([0] * n, 0)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 99), -1)))           # no subarray at all
    return tests
