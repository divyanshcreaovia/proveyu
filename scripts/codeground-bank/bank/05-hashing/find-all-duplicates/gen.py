def generate(rng, h):
    def make(n, d):
        # d values appear twice, n - 2d values once, all from 1..n
        vals = rng.sample(range(1, n + 1), n - d)
        v = vals + vals[:d]
        rng.shuffle(v)
        return h.case(v)

    tests = [h.case([1, 1]), h.case([2, 1]), h.case([2, 2]), h.case([1, 1, 2, 2]), h.case([4, 3, 2, 1]), h.case([3, 3, 1, 1, 2, 2]),
             h.case([5, 5, 4, 4, 3]), h.case([1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 10]), h.case([10, 10, 9, 9, 8, 8, 7, 7, 6, 6])]
    for _ in range(36):
        n = rng.randint(1, 10)
        tests.append(make(n, rng.randint(0, n // 2)))
    for _ in range(10):
        n = rng.randint(100, 5000)
        tests.append(make(n, rng.randint(0, n // 2)))
    tests.append(h.stress(make(90000, 0)))
    tests.append(h.stress(make(70000, 35000)))
    tests.append(h.stress(make(80000, 12345)))
    return tests
