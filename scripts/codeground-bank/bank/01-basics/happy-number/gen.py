def generate(rng, h):
    tests = [h.case(v) for v in (3, 4, 13, 23, 28, 31, 32, 44, 49, 68, 70, 82, 86, 89, 91, 94, 97, 100, 145, 1000000000,
                                  2147483647, 1111111, 999999999, 444444444)]
    for _ in range(16):
        tests.append(h.case(rng.randint(1, 1000)))
    for _ in range(14):
        tests.append(h.case(rng.randint(1000, h.INT_MAX)))
    tests.append(h.stress(h.case(1999999999)))
    tests.append(h.stress(h.case(2147483646)))
    return tests
