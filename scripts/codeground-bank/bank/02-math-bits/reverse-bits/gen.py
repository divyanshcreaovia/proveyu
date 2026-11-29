def generate(rng, h):
    tests = [h.case(n) for n in (2, 3, 4, 5, 8, 15, 16, 255, 256, 65535, 65536, 1 << 15, 1 << 16, 1 << 29)]
    for _ in range(15):
        tests.append(h.case(rng.randint(0, 1000)))
    for _ in range(20):
        tests.append(h.case(rng.randint(0, h.INT_MAX)))
    for n in (1 << 30, h.INT_MAX - 1, 1431655765, 715827882):
        tests.append(h.stress(h.case(n)))
    return tests
