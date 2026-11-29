def generate(rng, h):
    tests = [h.case(1, 1), h.case(1, 5000), h.case(2, 1), h.case(2, 2), h.case(3, 1), h.case(3, 2), h.case(3, 3),
             h.case(7, 3), h.case(10, 1), h.case(10, 10), h.case(5000, 1), h.case(1, 2), h.case(2, 5000), h.case(6, 7)]
    for _ in range(20):
        tests.append(h.case(rng.randint(1, 30), rng.randint(1, 30)))
    for _ in range(14):
        tests.append(h.case(rng.randint(30, 5000), rng.randint(1, 5000)))
    tests.append(h.stress(h.case(5000, 5000)))
    tests.append(h.stress(h.case(5000, 2)))
    tests.append(h.stress(h.case(4999, 4987)))
    return tests
