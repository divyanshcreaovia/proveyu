def generate(rng, h):
    edges = [2, 25, 28, 51, 53, 676, 677, 700, 704, 18277, 18279, 475254, 475255, 12356630, 12356631, 321272406,
             321272407, 1000000000, 2147483646, 26 * 26 * 26, 26 ** 4 + 26 ** 3]
    tests = [h.case(v) for v in edges]
    for _ in range(14):
        tests.append(h.case(rng.randint(1, 1000)))
    for _ in range(10):
        tests.append(h.case(rng.randint(1000, 10 ** 6)))
    for _ in range(10):
        tests.append(h.case(rng.randint(10 ** 6, h.INT_MAX)))
    tests.append(h.stress(h.case(2147483640)))
    tests.append(h.stress(h.case(2088270645)))
    return tests
