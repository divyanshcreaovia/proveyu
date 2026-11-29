def generate(rng, h):
    M = h.INT_MAX
    fixed = [2, 3, 5, 9, 10, 16, 17, 24, 25, 26, 100, 101, 1000000, 999999, 46339 * 46339, 46339 * 46339 - 1,
             46340 * 46340 - 1, 46340 * 46340 + 1, 2**31 - 2**20, 2**30, 2**30 - 1]
    tests = [h.case(v) for v in fixed]
    for _ in range(12):
        tests.append(h.case(rng.randint(0, 1000)))
    for _ in range(12):
        r = rng.randint(2, 46340)
        tests.append(h.case(r * r + rng.choice([-1, 0, 1])))
    for _ in range(15):
        tests.append(h.case(rng.randint(0, M)))
    tests.append(h.stress(h.case(M - 2)))
    tests.append(h.stress(h.case(M - 1)))
    tests.append(h.stress(h.case(M - 47483647)))
    return tests
