def generate(rng, h):
    M = 10 ** 9 + 7
    tests = [h.case(a, b) for a, b in ((0, 0), (1, 0), (0, 1), (1, 1000000000), (2, 30), (2, 31), (2, 62), (10, 9),
                                       (M, 0), (M, 1), (M, 5), (2 * M, 3), (M + 1, 1000000000), (M - 1, 1000000000),
                                       (M - 1, 999999999), (h.INT_MAX, 1000000000), (h.INT_MAX, 1), (2, 999999999),
                                       (3, 1000000000), (123456789, 987654321))]
    for _ in range(14):
        tests.append(h.case(rng.randint(0, 20), rng.randint(0, 20)))
    for _ in range(10):
        tests.append(h.case(rng.randint(0, h.INT_MAX), rng.randint(0, 1000)))
    for _ in range(10):
        tests.append(h.case(rng.randint(0, h.INT_MAX), rng.randint(0, 10 ** 9)))
    # b close to 10^9: multiplying b times does ~10^9 steps
    tests.append(h.stress(h.case(999999999, 999999999)))
    tests.append(h.stress(h.case(rng.randint(2, h.INT_MAX), 999999998)))
    tests.append(h.stress(h.case(2147483646, 999999997)))
    return tests
