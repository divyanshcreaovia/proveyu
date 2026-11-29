def generate(rng, h):
    tests = [h.case(v) for v in (1, 2, 5, 8, 13, 14, 15, 100, 188, 191, 192, 1000, 2888, 2889, 2890, 2891, 2892, 38888,
                                 38889, 38890, 38893, 488889, 488890, 5888889, 5888890, 68888889, 68888890, 788888889,
                                 788888890, 788888898, 2147483646, 2147483640, 999999999)]
    for _ in range(12):
        tests.append(h.case(rng.randint(1, 300)))
    for _ in range(8):
        tests.append(h.case(rng.randint(300, 10 ** 6)))
    for _ in range(8):
        tests.append(h.case(rng.randint(10 ** 6, h.INT_MAX)))
    # walking the numbers one by one takes ~2.3 x 10^8 steps here
    tests.append(h.stress(h.case(2147483645)))
    tests.append(h.stress(h.case(2147483600)))
    tests.append(h.stress(h.case(2100000000)))
    return tests
