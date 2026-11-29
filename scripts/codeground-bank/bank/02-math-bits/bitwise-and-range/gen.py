def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case(a, b) for a, b in ((0, 1), (1, 1), (1, 3), (2, 3), (4, 7), (7, 8), (8, 15), (6, 7), (0, M), (M, M),
                                       (M - 1, M), (M - 5, M), (1023, 1024), (1024, 2047), (1 << 30, (1 << 30) + 1000))]
    for _ in range(20):
        a = rng.randint(0, 64)
        tests.append(h.case(a, a + rng.randint(0, 64)))
    # brute.py stops once the AND is 0, so every non-stress test either has a short range or reaches 0 quickly
    for _ in range(10):
        a = rng.randint(0, M - 2000)
        tests.append(h.case(a, a + rng.randint(0, 2000)))
    for _ in range(6):
        a = rng.randint(0, 4000)
        tests.append(h.case(a, rng.randint(a, M)))
    for _ in range(6):
        a = (1 << rng.randint(12, 30)) - rng.randint(1, 1000)
        tests.append(h.case(a, rng.randint(a, M)))
    # a long range whose AND stays nonzero: a loop over the range (even one that stops at 0) is too slow
    for a, b in ((1 << 30, M), (2, M), (3 << 29, M), ((1 << 30) + 1, M - 1)):
        tests.append(h.stress(h.case(a, b)))
    return tests
