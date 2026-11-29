def generate(rng, h):
    M = h.INT_MAX
    tests = [h.case(n) for n in (2, 5, 6, 8, 9, 15, 16, 31, 32, 33, 100, 1000, 1023, 1024, 65535, 65536)]
    tests += [h.case(n) for n in (M, M - 1, 1 << 30, (1 << 30) + 1, 999999999)]
    for _ in range(15):
        tests.append(h.case(rng.randint(1, 200)))
    for _ in range(10):
        tests.append(h.case(rng.randint(201, 10**5)))
    for _ in range(10):
        tests.append(h.case(rng.randint(10**5, M)))
    # counting bit by bit for every number up to n is about 2 x 10^9 steps per test
    for n in (M - 2, 2147483000, 2000000000, 1999999999):
        tests.append(h.stress(h.case(n)))
    return tests
