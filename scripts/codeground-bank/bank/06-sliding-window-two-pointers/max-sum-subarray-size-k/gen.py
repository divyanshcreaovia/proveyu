def generate(rng, h):
    M = 10 ** 4
    N = 10 ** 5
    tests = [h.case([5], 1), h.case([-M], 1), h.case([M] * 5, 5), h.case([-M] * 5, 3), h.case([1, 2, 3, 4, 5], 2),
             h.case([5, 4, 3, 2, 1], 2), h.case([-1, -2, -3], 1), h.case([0, 0, 0, 0], 2), h.case([3, -1, -1, 3], 4),
             h.case([1, -5, 1, -5, 10, 10], 2), h.case([10, 10, -50, 1, 1], 2), h.case([-3, -2, -1], 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, -20, 20), rng.randint(1, n)))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(h.ints(rng, n, -M, M), rng.randint(1, n)))
    # small values keep the inputs inside the data budget (the extremes are in the smaller tests)
    tests.append(h.stress(h.case(h.ints(rng, N, -99, 99), N // 2)))
    tests.append(h.stress(h.case([7] * N, N // 2)))
    tests.append(h.stress(h.case([-9] * N, N)))
    for _ in range(3):
        n = rng.randint(3000, 10000)
        tests.append(h.case(h.ints(rng, n, M - 5, M) if rng.random() < 0.5 else h.ints(rng, n, -M, -M + 5), rng.randint(1, n)))
    return tests
