def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([0]), h.case([1]), h.case([M]), h.case([0, 0, 0]), h.case([1, 1, 1]), h.case([5, 5, 5, 5, 5]),
             h.case([1, 2, 3, 4, 5]), h.case([5, 4, 3, 2, 1]), h.case([100, 0]), h.case([2, 2]), h.case([4, 4, 4, 4]),
             h.case([0, 1]), h.case([M] * 7), h.case([6, 6, 6, 6, 6, 6, 1])]
    for _ in range(36):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([3, 12, 20, M]))))
    for _ in range(10):
        n = rng.randint(50, 800)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([n // 2, n, 2 * n, M]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(h.ints(rng, n, 1000, 9999))))
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 9999))))
    tests.append(h.stress(h.case(sorted(h.ints(rng, n // 2, 0, 9999)))))
    return tests
