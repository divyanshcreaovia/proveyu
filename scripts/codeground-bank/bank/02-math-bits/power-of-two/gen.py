def generate(rng, h):
    tests = [h.case(1 << k) for k in range(0, 31, 2)]
    tests += [h.case(n) for n in (-1, -2, 2, 5, 6, 7, 9, 12, 15, 17, 31, 33, 63, 65, 96, 1000, 1024, 1025, 4095)]
    for k in (5, 11, 19, 27):
        tests.append(h.case(-(1 << k)))
        tests.append(h.case((1 << k) - 1))
        tests.append(h.case((1 << k) + 1))
    for _ in range(10):
        tests.append(h.case(rng.randint(h.INT_MIN, h.INT_MAX)))
    # the extremes: INT_MIN has one set bit too, and INT_MAX - 1 has many
    for n in (-(1 << 30), (1 << 30) - 1, (1 << 30) + 1, h.INT_MAX - 1):
        tests.append(h.stress(h.case(n)))
    return tests
