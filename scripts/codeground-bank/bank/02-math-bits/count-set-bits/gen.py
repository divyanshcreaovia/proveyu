def generate(rng, h):
    tests = [h.case(n) for n in (2, 3, 4, 5, 6, 255, 256, 1023, 65535, 65536, 715827882, 1073741824, 1073741823 - 1)]
    for k in (3, 10, 20, 29):
        tests.append(h.case((1 << k) - 1))
        tests.append(h.case((1 << k) + 1))
    for _ in range(15):
        tests.append(h.case(rng.randint(0, 1000)))
    for _ in range(15):
        tests.append(h.case(rng.randint(0, h.INT_MAX)))
    for n in (h.INT_MAX - 1, h.INT_MAX - 2, (1 << 30) - 1, 1879048192):
        tests.append(h.stress(h.case(n)))
    return tests
