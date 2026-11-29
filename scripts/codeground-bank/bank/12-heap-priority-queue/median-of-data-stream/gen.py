def generate(rng, h):
    M = 10**4
    tests = [h.case([5]), h.case([-M]), h.case([M, -M]), h.case([M, M, M]), h.case([-M, -M, M, M]), h.case([1, 2, 3, 4, 5, 6]),
             h.case([6, 5, 4, 3, 2, 1]), h.case([0, 0, 0, 0]), h.case([1, -1, 2, -2, 3, -3]), h.case([2, 3, 4]),
             h.case([5, 15, 1, 3])]
    for _ in range(26):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, -rng.choice([3, 50, M]), rng.choice([3, 50, M]))))
    for _ in range(12):
        n = rng.randint(100, 2000)
        tests.append(h.case(h.ints(rng, n, -M, M)))
    n = 10**5
    tests.append(h.stress(h.case(h.ints(rng, n, -M, M))))
    tests.append(h.stress(h.case([M - i // 6 for i in range(6 * 10**4)])))
    tests.append(h.stress(h.case([(i % 2) * M for i in range(6 * 10**4)])))
    return tests
