def generate(rng, h):
    def cars(n, target, smax):
        return h.case(target, h.distinct(rng, n, 0, target - 1), h.ints(rng, n, 1, smax))

    M = 10**6
    tests = [h.case(10, [0], [1]), h.case(M, [M - 1], [M]), h.case(M, [0], [1]), h.case(1, [0], [1]),
             h.case(12, [10, 8, 0, 5, 3], [2, 4, 1, 1, 3]), h.case(10, [3], [3]), h.case(100, [0, 2, 4], [4, 2, 1]),
             h.case(10, [0, 4, 2], [2, 1, 3]), h.case(10, [6, 8], [3, 2]), h.case(10, [0, 5], [2, 1]),
             h.case(10, [1, 2, 3, 4], [1, 1, 1, 1]), h.case(10, [1, 2, 3, 4], [4, 3, 2, 1]),
             h.case(M, [0, 1], [M, 1]), h.case(M, [0, M - 1], [1, M])]
    for _ in range(30):
        n = rng.randint(1, 10)
        target = rng.randint(n, rng.choice([12, 30, 1000]))
        tests.append(cars(n, target, rng.choice([3, 10, 100])))
    for _ in range(8):
        n = rng.randint(50, 400)
        tests.append(cars(n, rng.randint(n, M), rng.choice([10, 1000, M])))
    n = 5 * 10**4
    tests.append(h.stress(h.case(M, h.distinct(rng, n, 0, M - 1), [7] * n)))          # equal speeds: every car its own fleet
    tests.append(h.stress(cars(n, M, 100)))
    pos = sorted(h.distinct(rng, n, 0, M - 1))
    tests.append(h.stress(h.case(M, pos, [(n - i) // 500 + 1 for i in range(n)])))
    return tests
