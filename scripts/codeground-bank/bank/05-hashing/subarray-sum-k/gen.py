def generate(rng, h):
    tests = [h.case([5], 5), h.case([5], -5), h.case([0], 0), h.case([1000] * 10, 10000), h.case([-1000] * 10, -3000),
             h.case([0] * 10, 0), h.case([1, -1] * 5, 0), h.case([1, 2, 3, 4, 5], 15), h.case([1, 2, 3, 4, 5], 100),
             h.case([-1, -1, 1], 0), h.case([3, -3, 3, -3], 3)]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo = rng.choice([1, 3, 10, 1000])
        v = h.ints(rng, n, -lo, lo)
        i = rng.randrange(n)
        j = rng.randint(i, n - 1)
        tests.append(h.case(v, rng.choice([sum(v[i:j + 1]), rng.randint(-2 * lo, 2 * lo)])))
    for _ in range(10):
        n = rng.randint(100, 1000)
        lo = rng.choice([1, 10, 1000])
        v = h.ints(rng, n, -lo, lo)
        i = rng.randrange(n)
        tests.append(h.case(v, sum(v[i:rng.randint(i, n - 1) + 1])))
    n = 100000
    tests.append(h.stress(h.case(h.ints(rng, n, -100, 100), 37)))
    tests.append(h.stress(h.case(h.ints(rng, n, -1, 1), 0)))
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 99), 10 ** 7)))      # never reached: every pair is checked
    return tests
