def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([0]), h.case([-M]), h.case([M]), h.case([-M, M]), h.case([-M, -M, M, M]), h.case([-5, -4, -3, -2, -1]),
             h.case([1, 2, 3, 4, 5]), h.case([-3, -3, 0, 3, 3]), h.case([0, 0, 0]), h.case([-7, -3, 2, 3, 11]),
             h.case([-1, 0, 1]), h.case([-2, 1]), h.case([-1, 2]), h.case([7, 7, 7, 7])]
    for _ in range(25):
        n = rng.randint(1, 10)
        lo, hi = rng.choice([(-10, 10), (-100, 0), (0, 100), (-M, M)])
        tests.append(h.case(h.sorted_ints(rng, n, lo, hi)))
    for _ in range(10):
        tests.append(h.case(h.sorted_ints(rng, rng.randint(100, 2000), -M, M)))
    tests.append(h.stress(h.case(h.sorted_ints(rng, M, -M, M))))
    tests.append(h.stress(h.case(h.sorted_ints(rng, M, -M, -1))))
    tests.append(h.stress(h.case([-M] * (M // 2) + [M] * (M // 2))))
    return tests
