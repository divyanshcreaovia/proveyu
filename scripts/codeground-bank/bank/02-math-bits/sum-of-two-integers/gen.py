def generate(rng, h):
    tests = [h.case(a, b) for a, b in ((0, 1), (1, 0), (0, -1), (-1, 0), (-1, -1), (1, -1), (5, -5), (-1000, 0), (0, 1000),
                                       (1000, -1), (-1, 1000), (512, 512), (-512, -512), (511, 1), (-513, 1), (999, -1000))]
    for _ in range(20):
        tests.append(h.case(rng.randint(-20, 20), rng.randint(-20, 20)))
    for _ in range(20):
        tests.append(h.case(rng.randint(-1000, 1000), rng.randint(-1000, 1000)))
    for a, b in ((-1000, -1000), (1000, 1000), (-1000, 1000), (1000, -999)):
        tests.append(h.stress(h.case(a, b)))
    return tests
