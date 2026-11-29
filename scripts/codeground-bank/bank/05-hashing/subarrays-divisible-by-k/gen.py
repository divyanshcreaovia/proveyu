def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([5], 5), h.case([5], 2), h.case([0], 2), h.case([-M], M), h.case([M] * 10, M), h.case([-M, M, -M], 3),
             h.case([0] * 10, 7), h.case([1, 2, 3, 4, 5], 2), h.case([-1, -2, -3], 3), h.case([4, 5, 0, -2, -3, 1], 5)]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo = rng.choice([5, 20, M])
        tests.append(h.case(h.ints(rng, n, -lo, lo), rng.randint(2, rng.choice([5, 20, M]))))
    for _ in range(10):
        n = rng.randint(100, 1000)
        tests.append(h.case(h.ints(rng, n, -M, M), rng.randint(2, M)))
    n = 50000
    tests.append(h.stress(h.case(h.ints(rng, n, -M, M), 9973)))
    tests.append(h.stress(h.case([0] * n, 2)))                          # every subarray: 1250025000
    tests.append(h.stress(h.case(h.ints(rng, n, -M, M), 2)))
    return tests
