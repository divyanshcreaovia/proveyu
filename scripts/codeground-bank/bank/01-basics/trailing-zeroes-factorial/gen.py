def generate(rng, h):
    tests = [h.case(v) for v in (1, 2, 3, 4, 9, 10, 11, 26, 49, 50, 99, 100, 124, 125, 126, 624, 625, 3124, 3125, 15625,
                                 78125, 390625, 1953125, 9765625, 48828125, 244140625, 244140624, 999999999, 2 * 10 ** 8)]
    for _ in range(12):
        tests.append(h.case(rng.randint(0, 1000)))
    for _ in range(8):
        tests.append(h.case(rng.randint(1000, 10 ** 6)))
    for _ in range(6):
        tests.append(h.case(rng.randint(10 ** 6, 10 ** 9)))
    # counting the factors of 5 of every i <= n takes ~10^9 steps
    tests.append(h.stress(h.case(999999990)))
    tests.append(h.stress(h.case(976562500)))
    tests.append(h.stress(h.case(rng.randint(9 * 10 ** 8, 10 ** 9))))
    return tests
