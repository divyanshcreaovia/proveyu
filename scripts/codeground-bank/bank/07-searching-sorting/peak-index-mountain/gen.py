def mountain(rng, n, peak=None, top=10**6):
    p = rng.randint(1, n - 2) if peak is None else peak
    v = rng.randint(max(p, n - 1 - p), top)
    left = sorted(rng.sample(range(v), p))
    right = sorted(rng.sample(range(v), n - 1 - p), reverse=True)
    return left + [v] + right


def generate(rng, h):
    tests = [h.case([0, 1, 0]), h.case([0, 10**6, 0]), h.case([1, 2, 3, 1]), h.case([3, 2, 1, 0][::-1] + [2]),
             h.case([0, 5, 4, 3, 2, 1]), h.case([0, 1, 2, 3, 4, 5, 0]), h.case([10, 20, 15, 2, 1]),
             h.case([999999, 1000000, 999998]), h.case([0, 2, 1, 0])]
    for _ in range(30):
        n = rng.randint(3, 10)
        tests.append(h.case(mountain(rng, n, top=rng.choice([20, 1000, 10**6]))))
    for _ in range(10):
        n = rng.randint(11, 2000)
        tests.append(h.case(mountain(rng, n, peak=rng.choice([1, n - 2, None, None]))))
    n = 5 * 10**4
    tests.append(h.stress(h.case(mountain(rng, n, peak=1))))
    tests.append(h.stress(h.case(mountain(rng, n, peak=n - 2))))
    tests.append(h.stress(h.case(mountain(rng, n))))
    return tests
