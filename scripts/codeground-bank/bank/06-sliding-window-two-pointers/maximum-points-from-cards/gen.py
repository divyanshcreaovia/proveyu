def generate(rng, h):
    M = 10 ** 4
    N = 10 ** 5
    tests = [h.case([5], 1), h.case([1, 2, 3, 4, 5, 6, 1], 3), h.case([2, 2, 2], 2), h.case([9, 7, 7, 9, 7, 7, 9], 7),
             h.case([1, 1000, 1], 1), h.case([1, 79, 80, 1, 1, 1, 200, 1], 3), h.case([M, 1, 1, 1, M], 2), h.case([1, M, M, 1], 2),
             h.case([100, 40, 17, 9, 73, 75], 3), h.case([1, 2, 3], 3), h.case([3, 2, 1], 1), h.case([1, 2, 3], 1)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([10, 100, M])), rng.randint(1, n)))
    for _ in range(10):
        n = rng.randint(100, 2000)
        tests.append(h.case(h.ints(rng, n, 1, M), rng.randint(1, n)))
    tests.append(h.stress(h.case(h.ints(rng, N, 1, M), N // 2)))
    tests.append(h.stress(h.case([9999] * N, N)))
    tests.append(h.stress(h.case(h.ints(rng, N, 1, M), N - 1)))
    tests.append(h.stress(h.case([1] * (N // 2) + [M] * (N // 2), N // 2 + 7)))
    return tests
