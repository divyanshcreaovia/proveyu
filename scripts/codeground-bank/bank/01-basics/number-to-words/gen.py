def generate(rng, h):
    vals = list(range(1, 21)) + [21, 30, 45, 99, 101, 110, 115, 999, 1000, 1001, 1010, 1100, 10000, 100000, 100001,
                                 999999, 1000001, 1000100, 10000000, 100000000, 999999999, 1000000000, 1000000001,
                                 2000000000, 1001001001, 1010010010, 2000000019, 1100000000, 12000000, 7000017]
    tests = [h.case(v) for v in vals]
    for _ in range(10):
        tests.append(h.case(rng.randint(0, 999)))
    for _ in range(8):
        tests.append(h.case(rng.randint(1000, 10 ** 6)))
    for _ in range(10):
        tests.append(h.case(rng.randint(10 ** 6, h.INT_MAX)))
    tests.append(h.stress(h.case(1777777777)))
    tests.append(h.stress(h.case(2147483646)))
    return tests
