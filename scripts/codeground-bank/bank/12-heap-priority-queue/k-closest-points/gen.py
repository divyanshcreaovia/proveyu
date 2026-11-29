def generate(rng, h):
    M = 10**4

    def pts(n, r):
        return [[rng.randint(-r, r), rng.randint(-r, r)] for _ in range(n)]

    tests = [h.case([[0, 0]], 1), h.case([[M, M], [-M, -M]], 1), h.case([[M, M], [-M, -M]], 2), h.case([[1, 3], [-2, 2]], 1),
             h.case([[3, 3], [5, -1], [-2, 4]], 2), h.case([[1, 0], [0, 1], [-1, 0], [0, -1]], 4),
             h.case([[0, 1], [1, 0], [0, 1], [1, 0]], 3), h.case([[3, 4], [4, 3], [-3, -4], [5, 0], [0, -5]], 5),
             h.case([[2, 2]] * 5, 2), h.case([[-M, 0], [0, M], [M, 0], [0, -M], [0, 0]], 3)]
    for _ in range(26):
        n = rng.randint(1, 10)
        tests.append(h.case(pts(n, rng.choice([3, 10, M])), rng.randint(1, n)))
    for _ in range(12):
        n = rng.randint(100, 1000)
        tests.append(h.case(pts(n, rng.choice([20, M])), rng.randint(1, n)))
    n = 5 * 10**4
    tests.append(h.stress(h.case(pts(n, M), n // 2)))
    tests.append(h.stress(h.case(pts(n, 30), n)))
    tests.append(h.stress(h.case(pts(n, 100), 10)))
    return tests
