def generate(rng, h):
    tests = [h.case(n) for n in list(range(3, 31)) + [45, 99, 100, 101, 10000]]
    for _ in range(10):
        tests.append(h.case(rng.randint(31, 300)))
    for _ in range(6):
        tests.append(h.case(rng.randint(301, 10000)))
    tests.append(h.stress(h.case(9999)))
    tests.append(h.stress(h.case(9998)))
    return tests
