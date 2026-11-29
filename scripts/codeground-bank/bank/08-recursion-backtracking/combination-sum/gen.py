def generate(rng, h):
    tests = [h.case([2], 40), h.case([40], 40), h.case([40], 39), h.case([3], 40), h.case([2], 2), h.case([39, 40], 1),
             h.case([2, 40], 40), h.case([3, 5], 1), h.case([3, 5], 7), h.case([4, 6, 8], 9), h.case([2, 4, 8, 16, 32], 40),
             h.case([13, 7, 11], 40), h.case(list(range(40, 1, -10)), 40)]
    for _ in range(25):
        tests.append(h.case(h.distinct(rng, rng.randint(1, 4), 2, 15), rng.randint(1, 20)))
    for _ in range(15):
        tests.append(h.case(h.distinct(rng, rng.randint(2, 6), 2, 25), rng.randint(10, 30)))
    for _ in range(8):
        tests.append(h.case(h.distinct(rng, rng.randint(7, 30), 2, 40), rng.randint(20, 40)))
    # the largest outputs: many small candidates and the largest target
    tests.append(h.stress(h.case(h.perm(rng, 30, 2), 40)))
    tests.append(h.stress(h.case(list(range(2, 32)), 39)))
    tests.append(h.stress(h.case(h.distinct(rng, 30, 2, 40), 40)))
    return tests
