def generate(rng, h):
    mx = h.INT_MAX
    tests = [h.case(v) for v in (1, 5, 19, 91, 100, 101, 909, 1234567890, 1999999999, 2000000000, 1111111111,
                                  999999999, 100000000, 2147483646, 1073741824, 123456789)]
    for _ in range(14):
        tests.append(h.case(rng.randint(0, 1000)))
    for _ in range(14):
        tests.append(h.case(rng.randint(10 ** 5, 10 ** 8)))
    for _ in range(10):
        tests.append(h.case(rng.randint(10 ** 9, mx)))
    tests.append(h.stress(h.case(1999999998)))
    tests.append(h.stress(h.case(mx - 10)))
    return tests
