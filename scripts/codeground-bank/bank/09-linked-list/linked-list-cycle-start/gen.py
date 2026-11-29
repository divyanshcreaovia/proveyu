def generate(rng, h):
    tests = [h.case(h.cyc([1], -1)), h.case(h.cyc([1], 0)), h.case(h.cyc([1, 2], 1)), h.case(h.cyc([3, 2, 0, -4], 1)),
             h.case(h.cyc([5, 5, 5, 5], 2)), h.case(h.cyc([1, 2, 3], -1))]
    for _ in range(30):
        n = rng.randint(1, 60)
        tests.append(h.case(h.cyc(h.ints(rng, n, -10**5, 10**5), rng.randint(-1, n - 1))))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(h.cyc(h.ints(rng, n, -10**5, 10**5), rng.choice([-1, 0, n - 1, rng.randint(0, n - 1)]))))
    for pos in (-1, 0, 9999, 5000):
        tests.append(h.stress(h.case(h.cyc(h.ints(rng, 10**4, -10**5, 10**5), pos))))
    return tests
