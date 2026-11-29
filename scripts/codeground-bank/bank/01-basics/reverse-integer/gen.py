def generate(rng, h):
    tests = [h.case(v) for v in (1, -1, 9, 10, -10, 100, 1000000000, -1000000000, 1463847412, -1463847412, 1463847413,
                                 -1463847413, 1563847412, -1563847412, 1463847421, 2147483641, 1147483647, -2147483641,
                                 1000000003, 1000000002, 1999999999, 1234567809, -2147447412, 2147447412, 1056389759)]
    for _ in range(12):
        tests.append(h.case(rng.randint(-9999, 9999)))
    for _ in range(10):
        tests.append(h.case(rng.randint(-10 ** 9, 10 ** 9)))
    for _ in range(10):
        tests.append(h.case(rng.choice((-1, 1)) * rng.randint(10 ** 9, h.INT_MAX)))
    tests.append(h.stress(h.case(1463847402)))
    tests.append(h.stress(h.case(-2147483412)))
    return tests
