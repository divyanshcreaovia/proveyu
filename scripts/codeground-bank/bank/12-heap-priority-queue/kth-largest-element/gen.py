def generate(rng, h):
    M = 10**4
    tests = [h.case([5], 1), h.case([-M], 1), h.case([M, -M], 1), h.case([M, -M], 2), h.case([3, 3, 3, 3], 2),
             h.case([1, 2, 3, 4, 5], 5), h.case([5, 4, 3, 2, 1], 1), h.case([3, 2, 1, 5, 6, 4], 2),
             h.case([3, 2, 3, 1, 2, 4, 5, 5, 6], 4), h.case([-1, -2, -3, -4], 3), h.case([0, 0, 1, 1], 3)]
    for _ in range(26):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, rng.choice([-5, -M]), rng.choice([5, M])), rng.randint(1, n)))
    for _ in range(12):
        n = rng.randint(100, 3000)
        tests.append(h.case(h.ints(rng, n, -M, M), rng.randint(1, n)))
    n = 10**5
    tests.append(h.stress(h.case(h.ints(rng, n, -M, M), n // 2)))
    tests.append(h.stress(h.case(sorted(h.ints(rng, n, -M, M)), n // 2 + 7)))
    tests.append(h.stress(h.case([7] * n, n // 3)))
    return tests
