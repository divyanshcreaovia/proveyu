def generate(rng, h):
    tests = [h.case(v) for v in (2, 9, 10, 11, 12, 19, 20, 21, 101, 110, 111, 199, 200, 999, 1000, 1001, 1111, 1999,
                                 2000, 9999, 10000, 111111111, 199999999, 999999999, 101010101, 110000000)]
    for _ in range(14):
        tests.append(h.case(rng.randint(0, 2000)))
    for _ in range(8):
        tests.append(h.case(rng.randint(2000, 10 ** 6)))
    for _ in range(8):
        tests.append(h.case(rng.randint(10 ** 6, 10 ** 9)))
    # counting the ones of every number up to n takes ~10^9 steps
    tests.append(h.stress(h.case(999999998)))
    tests.append(h.stress(h.case(987654321)))
    tests.append(h.stress(h.case(911111111)))
    return tests
