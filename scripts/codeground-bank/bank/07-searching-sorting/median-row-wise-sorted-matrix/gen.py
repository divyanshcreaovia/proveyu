def rowsorted(rng, r, c, lo=1, hi=2000):
    return [sorted(rng.randint(lo, hi) for _ in range(c)) for _ in range(r)]


def generate(rng, h):
    tests = [h.case([[1]]), h.case([[2000]]), h.case([[1, 2, 3]]), h.case([[1], [2], [3]]), h.case([[1, 3, 5], [2, 6, 9], [3, 6, 9]]),
             h.case([[1, 1, 1], [1, 1, 1], [1, 1, 1]]), h.case([[1, 1, 2000], [1, 2000, 2000], [2000, 2000, 2000]]),
             h.case([[7, 8, 9], [1, 2, 3], [4, 5, 6]]), h.case([[1, 2000, 2000, 2000, 2000]]), h.case([[5], [4], [3], [2], [1]]),
             h.case([[1, 1, 1, 1, 1], [2000, 2000, 2000, 2000, 2000], [1000, 1000, 1000, 1000, 1000]])]
    for _ in range(30):
        r, c = rng.choice([1, 3, 5, 7, 9]), rng.choice([1, 3, 5, 7, 9])
        hi = rng.choice([5, 60, 2000])
        tests.append(h.case(rowsorted(rng, r, c, 1, hi)))
    for _ in range(12):
        r, c = rng.randrange(1, 100, 2), rng.randrange(1, 100, 2)
        tests.append(h.case(rowsorted(rng, r, c, 1, rng.choice([10, 2000]))))
    tests.append(h.stress(h.case(rowsorted(rng, 299, 299))))
    tests.append(h.stress(h.case([[1] * 150 + [2000] * 149 for _ in range(299)])))
    tests.append(h.stress(h.case(rowsorted(rng, 1, 299) * 299)))
    tests.append(h.stress(h.case(rowsorted(rng, 299, 1))))
    return tests
