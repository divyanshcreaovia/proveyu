LIMIT = 2 ** 31 - 1


def bounded(rng, n, p_zero, p_big, big=10):
    """n values in -10..10 where every zero-free run has |product| <= 2^31 - 1 (so every subarray product fits in 32 bits)."""
    out, run = [], 1
    for _ in range(n):
        r = rng.random()
        if r < p_zero:
            v = 0
        elif r < p_zero + p_big:
            v = rng.randint(2, big) * rng.choice([1, -1])
        else:
            v = rng.choice([1, -1])
        if v != 0 and run * abs(v) > LIMIT:
            v = rng.choice([1, -1, 0])
        run = 1 if v == 0 else run * abs(v)
        out.append(v)
    return out


def generate(rng, h):
    tests = [h.case([0]), h.case([-10]), h.case([10]), h.case([-2, -3]), h.case([-2, 0, -1]), h.case([2, 3, -2, 4]),
             h.case([0, 0, 0]), h.case([-1, -1, -1]), h.case([10] * 9), h.case([-10] * 9 + [-1]), h.case([-10] * 9),
             h.case([2] * 30 + [-2]), h.case([-2] * 31), h.case([-2, 3, -4]), h.case([3, -1, 4]), h.case([0, -3, 0, -2, 0]),
             h.case([-1, 2, 0, 5, -1, 3]), h.case([6, -3, -10, 0, 2])]
    for _ in range(36):
        n = rng.randint(1, 10)
        tests.append(h.case(bounded(rng, n, rng.choice([0.0, 0.15, 0.3]), 0.6)))
    for _ in range(10):
        n = rng.randint(100, 1000)
        tests.append(h.case(bounded(rng, n, rng.choice([0.0, 0.01, 0.05]), rng.choice([0.05, 0.2]))))
    n = 10 ** 5
    tests.append(h.stress(h.case(bounded(rng, n, 0.0, 0.0002, 2))))
    tests.append(h.stress(h.case(bounded(rng, n, 0.0, 0.0001, 10))))
    tests.append(h.stress(h.case(bounded(rng, n, 0.00005, 0.001))))
    return tests
