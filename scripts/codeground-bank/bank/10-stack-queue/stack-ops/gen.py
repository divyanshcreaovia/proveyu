def _ops(rng, n, p_pop, hi):
    ops = [0 if rng.random() < p_pop else rng.randint(1, hi) for _ in range(n)]
    if 0 not in ops:
        ops[rng.randrange(n)] = 0
    return ops


def generate(rng, h):
    M = 10 ** 4
    tests = [h.case([0]), h.case([M, 0]), h.case([1, 0, 0]), h.case([0, 0, 0, 5]), h.case([3, 3, 3, 0, 0, 0, 0]),
             h.case([1, 2, 3, 4, 5, 0, 0, 0, 0, 0]), h.case([M, 1, M, 0, 0, 0]), h.case([4, 0, 4, 0, 4, 0]),
             h.case([9, 8, 7, 0])]
    for _ in range(25):
        tests.append(h.case(_ops(rng, rng.randint(1, 10), rng.choice([0.3, 0.5, 0.7]), rng.choice([10, 100, M]))))
    for _ in range(10):
        tests.append(h.case(_ops(rng, rng.randint(50, 2000), rng.uniform(0.2, 0.7), M)))
    n = 10 ** 5
    tests.append(h.stress(h.case([rng.randint(1, M) for _ in range(n // 2)] + [0] * (n // 2))))
    tests.append(h.stress(h.case(_ops(rng, n, 0.5, M))))
    tests.append(h.stress(h.case([0] * n)))
    return tests
