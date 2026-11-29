def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case(0, 1), h.case(7, 7), h.case(7, 0), h.case(0, 7), h.case(M, M - 1), h.case(1 << 30, 1),
             h.case(6, 9), h.case(255, 256), h.case(1023, 1024), h.case(12, 3)]
    for _ in range(20):
        tests.append(h.case(rng.randint(0, 64), rng.randint(0, 64)))
    for _ in range(20):
        tests.append(h.case(rng.randint(0, M), rng.randint(0, M)))
    for a, b in ((0, M), (M, M), (1 << 30, (1 << 30) - 1), (715827882, 1431655765)):
        tests.append(h.stress(h.case(a, b)))
    return tests
