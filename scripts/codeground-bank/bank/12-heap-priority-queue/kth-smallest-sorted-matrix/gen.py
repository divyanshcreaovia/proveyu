def generate(rng, h):
    M = 10**4

    def sorted_matrix(r, c, step, lo=-M):
        m = [[0] * c for _ in range(r)]
        for i in range(r):
            for j in range(c):
                base = max(m[i - 1][j] if i else lo, m[i][j - 1] if j else lo)
                m[i][j] = min(M, base + rng.randint(0, step))
        return m

    def case(m, k=None):
        return h.case(m, k if k is not None else rng.randint(1, len(m) * len(m[0])))

    tests = [case([[5]], 1), case([[-M]], 1), case([[M]], 1), case([[1, 5, 9], [10, 11, 13], [12, 13, 15]], 8),
             case([[-5, -4], [-5, -4]], 2), case([[1, 2], [1, 3]], 3), case([[2, 2, 2], [2, 2, 2]], 4),
             case([[1, 2, 3, 4, 5]], 5), case([[1], [2], [3], [4], [5]], 1), case([[-M, 0], [0, M]], 4),
             case([[-M, 0], [0, M]], 3)]
    for _ in range(26):
        r, c = rng.randint(1, 5), rng.randint(1, 5)
        tests.append(case(sorted_matrix(r, c, rng.choice([0, 1, 3, 1000]))))
    for _ in range(12):
        r, c = rng.randint(10, 60), rng.randint(10, 60)
        tests.append(case(sorted_matrix(r, c, rng.choice([1, 5, 100]))))
    tests.append(h.stress(case(sorted_matrix(300, 300, 33), 300 * 300 // 2)))
    tests.append(h.stress(case(sorted_matrix(300, 300, 1, -150), 300 * 300)))
    tests.append(h.stress(case(sorted_matrix(300, 300, 66, -M), 7)))
    return tests
