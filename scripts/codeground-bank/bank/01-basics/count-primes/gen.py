def generate(rng, h):
    tests = [h.case(v) for v in (4, 5, 6, 7, 8, 9, 11, 12, 13, 25, 29, 30, 31, 97, 99, 101, 1000, 7919, 7920, 10000,
                                 65536, 100000, 999983, 1999993, 3000000)]
    for _ in range(14):
        tests.append(h.case(rng.randint(14, 1000)))
    for _ in range(8):
        tests.append(h.case(rng.randint(1000, 10 ** 5)))
    for _ in range(4):
        tests.append(h.case(rng.randint(10 ** 5, 10 ** 6)))
    # trial division of every number up to 5 x 10^6 is far slower than a sieve
    for v in (5000000, 4999999, 4999990, 4999963):
        tests.append(h.stress(h.case(v)))
    return tests
