def make(rng, n, rep=None, miss=None):
    if rep is None:
        rep, miss = rng.sample(range(1, n + 1), 2)
    a = [v for v in range(1, n + 1) if v != miss] + [rep]
    rng.shuffle(a)
    return a


def generate(rng, h):
    tests = [h.case([2, 2]), h.case([1, 3, 3]), h.case([3, 3, 1]), h.case([2, 2, 3]), h.case([1, 2, 2]),
             h.case([4, 3, 2, 4]), h.case([1, 2, 3, 4, 1]), h.case([5, 2, 3, 4, 5]), h.case([1, 2, 3, 4, 4]),
             h.case([2, 3, 4, 5, 2])]
    for _ in range(36):
        tests.append(h.case(make(rng, rng.randint(2, 12))))
    for _ in range(10):
        n = rng.randint(50, 5000)
        tests.append(h.case(make(rng, n, *rng.choice([(None, None), (1, n), (n, 1)]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(make(rng, n, n, n - 1))))
    tests.append(h.stress(h.case(make(rng, n))))
    tests.append(h.stress(h.case(make(rng, n // 2, 1, n // 2))))
    return tests
