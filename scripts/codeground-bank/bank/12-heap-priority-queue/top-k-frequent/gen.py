def generate(rng, h):
    M = 10**5

    def case(nums, k=None):
        d = len(set(nums))
        return h.case(nums, k if k is not None else rng.randint(1, d))

    tests = [case([7], 1), case([-M, M], 2), case([-M, M], 1), case([1, 1, 1, 2, 2, 3], 2), case([4, 4, 4, 4], 1),
             case([5, 4, 3, 2, 1], 3), case([1, 2, 2, 3, 3, 3, 4, 4, 4, 4], 4), case([0, 0, -1, -1, 2, 2], 2),
             case([M] * 3 + [-M] * 3 + [0] * 2, 2)]
    for _ in range(26):
        n = rng.randint(1, 12)
        tests.append(case(h.ints(rng, n, -rng.choice([3, 10, M]), rng.choice([3, 10, M]))))
    for _ in range(12):
        n = rng.randint(100, 3000)
        r = rng.choice([20, 300, M])
        tests.append(case(h.ints(rng, n, -r, r)))
    n = 8 * 10**4
    W = 10**5
    a = h.ints(rng, n, -W, W)
    tests.append(h.stress(h.case(a, 1000)))
    tests.append(h.stress(h.case(h.distinct(rng, n, -W, W), 50)))
    b = [int(rng.paretovariate(1.0)) % (W + 1) for _ in range(10**5)]
    tests.append(h.stress(case(b)))
    return tests
