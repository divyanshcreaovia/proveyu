def generate(rng, h):
    C = h.cyc
    tests = [h.case(C([1], -1)), h.case(C([1], 0)), h.case(C([1, 2], -1)), h.case(C([1, 2], 1)), h.case(C([-10**5, 10**5, 0], 2)),
             h.case(C([5, 5, 5, 5], -1)), h.case(C([5, 5, 5, 5], 3)), h.case(C([3, 2, 0, -4], 1))]
    for _ in range(30):
        n = rng.randint(1, 60)
        tests.append(h.case(C(h.ints(rng, n, -10**5, 10**5), rng.choice([-1, rng.randint(-1, n - 1)]))))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(C(h.ints(rng, n, -10**5, 10**5), rng.choice([-1, 0, n - 1, rng.randint(0, n - 1)]))))
    for pos in (-1, 0, 9999, 5000):
        tests.append(h.stress(h.case(C(h.ints(rng, 10**4, -10**5, 10**5), pos))))
    return tests
