def generate(rng, h):
    M = 10 ** 4
    N = 10 ** 5
    tests = [h.case([5], 1), h.case([-M], 1), h.case([1, 3, -1, -3, 5, 3, 6, 7], 3), h.case([1, -1], 1), h.case([9, 11], 2),
             h.case([4, -2], 2), h.case([7, 2, 4], 2), h.case([1, 2, 3, 4, 5], 3), h.case([5, 4, 3, 2, 1], 3),
             h.case([2, 2, 2, 2], 2), h.case([M, -M, M, -M], 3), h.case([-5, -1, -3, -4], 4), h.case([1, 3, 1, 2, 0, 5], 3)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, -20, 20), rng.randint(1, n)))
    for _ in range(10):
        n = rng.randint(100, 2000)
        tests.append(h.case(h.ints(rng, n, -M, M), rng.randint(1, n)))
    # small values keep the inputs inside the data budget
    tests.append(h.stress(h.case(h.ints(rng, N, 0, 99), N // 2)))
    tests.append(h.stress(h.case([999 - i * 1000 // N for i in range(N)], N // 2)))         # decreasing: the max leaves every step
    tests.append(h.stress(h.case([0] * N, N - 1)))
    return tests
