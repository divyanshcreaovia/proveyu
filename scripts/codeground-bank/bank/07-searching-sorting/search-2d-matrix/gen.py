def sorted_matrix(rng, r, c, lo=-10**4, hi=10**4):
    vals = sorted(rng.sample(range(lo, hi + 1), r * c))
    return [vals[i * c:(i + 1) * c] for i in range(r)]


def pick_target(rng, m, lo=-10**4, hi=10**4):
    flat = [x for row in m for x in row]
    k = rng.random()
    if k < 0.4:
        return rng.choice(flat)
    if k < 0.5:
        return rng.choice([flat[0], flat[-1], m[-1][0], m[0][-1]])
    if k < 0.6:
        return rng.choice([max(lo, flat[0] - 1), min(hi, flat[-1] + 1), lo, hi])
    have = set(flat)
    absent = [x + 1 for x in flat if x + 1 <= hi and x + 1 not in have]
    return rng.choice(absent) if absent else rng.randint(lo, hi)


def generate(rng, h):
    tests = [h.case([[5]], 5), h.case([[5]], 4), h.case([[5]], 6), h.case([[1, 3, 5, 7], [10, 11, 16, 20], [23, 30, 34, 60]], 3),
             h.case([[1, 3, 5, 7], [10, 11, 16, 20], [23, 30, 34, 60]], 13), h.case([[1, 3, 5, 7], [10, 11, 16, 20], [23, 30, 34, 60]], 60),
             h.case([[1, 3, 5, 7], [10, 11, 16, 20], [23, 30, 34, 60]], 1), h.case([[1, 3, 5, 7], [10, 11, 16, 20], [23, 30, 34, 60]], 8),
             h.case([[-10000, 10000]], -10000), h.case([[-10000], [10000]], 10000), h.case([[-10000], [10000]], 0),
             h.case([[1, 1, 2], [3, 3, 3]], 3), h.case([[1, 1, 2], [3, 3, 3]], -10000)]
    for _ in range(30):
        r, c = rng.randint(1, 6), rng.randint(1, 6)
        lo = rng.randint(-10**4, 0)
        m = sorted_matrix(rng, r, c, lo, lo + rng.randint(r * c, 100))
        tests.append(h.case(m, pick_target(rng, m)))
    for _ in range(12):
        r, c = rng.randint(1, 60), rng.randint(1, 60)
        m = sorted_matrix(rng, r, c)
        tests.append(h.case(m, pick_target(rng, m)))
    for t in (0, 1, 2):
        m = sorted_matrix(rng, 100, 100)
        target = [m[99][99], m[0][0] - 1 if m[0][0] > -10**4 else 10**4, m[57][31]][t]
        tests.append(h.stress(h.case(m, target)))
    return tests
