def generate(rng, h):
    tests = [h.case([1], 1), h.case([30], 30), h.case([30], 1), h.case([1] * 20, 20), h.case([1] * 20, 30),
             h.case([1] * 20, 7), h.case([2] * 20, 30), h.case(list(range(1, 21)), 1), h.case([15, 15, 15], 30),
             h.case([10, 1, 2, 7, 6, 1, 5], 8), h.case([2, 5, 2, 1, 2], 5), h.case([29, 30, 28], 27)]
    for _ in range(25):
        tests.append(h.case(h.ints(rng, rng.randint(1, 8), 1, 12), rng.randint(1, 20)))
    for _ in range(15):
        tests.append(h.case(h.ints(rng, rng.randint(8, 14), 1, 30), rng.randint(10, 30)))
    for _ in range(4):
        tests.append(h.case(h.ints(rng, 20, 1, 5), rng.randint(15, 30)))
    tests.append(h.stress(h.case(h.perm(rng, 20), 30)))
    tests.append(h.stress(h.case(h.ints(rng, 20, 1, 4), 30)))
    tests.append(h.stress(h.case([1, 2] * 10, 30)))
    tests.append(h.stress(h.case(h.ints(rng, 20, 1, 10), 30)))
    return tests
