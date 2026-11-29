def generate(rng, h):
    B = 10**9
    tests = [h.case(l, r) for l, r in ((1, 2), (1, 3), (1, 4), (2, 2), (2, 3), (2, 4), (2, 5), (3, 3), (4, 7), (5, 8),
                                       (B, B), (B - 1, B), (B - 3, B), (1, B - 1), (1, B - 2), (1, B - 3), (2, B))]
    for _ in range(20):
        l = rng.randint(1, 40)
        tests.append(h.case(l, rng.randint(l, 60)))
    for _ in range(10):
        l = rng.randint(1, B - 5000)
        tests.append(h.case(l, l + rng.randint(0, 5000)))
    for _ in range(10):
        l = rng.randint(1, B)
        tests.append(h.case(l, rng.randint(l, B)))
    # a loop from l to r is about 10^9 steps per test
    for l, r in ((1, 999999999), (3, B), (2, 999999998), (4, 999999937)):
        tests.append(h.stress(h.case(l, r)))
    return tests
