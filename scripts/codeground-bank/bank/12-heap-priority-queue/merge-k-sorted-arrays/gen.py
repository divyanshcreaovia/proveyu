def generate(rng, h):
    M = 10**4

    def rows(k, lo_len, hi_len, lo=-M, hi=M):
        return [h.sorted_ints(rng, rng.randint(lo_len, hi_len), lo, hi) for _ in range(k)]

    tests = [h.case([[5]]), h.case([[-M], [M]]), h.case([[M], [-M]]), h.case([[1, 2, 3], [4, 5, 6]]),
             h.case([[4, 5, 6], [1, 2, 3]]), h.case([[2, 2, 2], [2, 2], [2]]), h.case([[1, 4, 5], [1, 3, 4], [2, 6]]),
             h.case([[-3, -2, -1], [0], [1, 2, 3]]), h.case([[i] for i in range(10, 0, -1)]), h.case([[1, 3, 5, 7, 9], [2, 4, 6, 8, 10]])]
    for _ in range(26):
        tests.append(h.case(rows(rng.randint(1, 6), 1, 6, -rng.choice([5, 50, M]), rng.choice([5, 50, M]))))
    for _ in range(12):
        k = rng.choice([2, 10, 100, 500])
        tests.append(h.case(rows(k, 1, max(1, 3000 // k))))
    tests.append(h.stress(h.case(rows(2 * 10**4, 5, 5, 0, 999))))
    tests.append(h.stress(h.case(rows(2, 2 * 10**4, 2 * 10**4, 0, M))))
    tests.append(h.stress(h.case([[v] * 5 for v in sorted(h.ints(rng, 10**4, 0, 99), reverse=True)])))
    return tests
