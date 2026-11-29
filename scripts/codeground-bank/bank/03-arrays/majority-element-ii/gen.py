def planted(rng, n, counts, lo, hi):
    """n values: each (value, count) in counts appears exactly count times, the rest is noise from lo..hi without those values."""
    vals = []
    used = set()
    for v, c in counts:
        vals += [v] * c
        used.add(v)
    while len(vals) < n:
        x = rng.randint(lo, hi)
        if x not in used:
            vals.append(x)
    rng.shuffle(vals)
    return vals


def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([7]), h.case([2, 2]), h.case([1, 2, 3]), h.case([4, 4, 4]), h.case([-B, B, -B]), h.case([B, -B]),
             h.case([1, 1, 2, 2, 3, 3]), h.case([1, 1, 1, 2, 2, 3]), h.case([5, 5, 5, 6, 6, 6, 7]),
             h.case([0, 0, 0, 0, 1, 1, 1, 1, 2]), h.case([1, 2, 3, 1, 2, 3, 1, 2, 3]), h.case([3, 3, 3, 3, 3, 1, 2, 4, 5]),
             h.case([-1, -1, -1, -2, -2, -2, -3, -3]), h.case([9, 8, 9, 8, 9, 8, 7, 7, 6, 6])]
    for _ in range(30):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, -3, 3)))
    for _ in range(10):
        n = rng.randint(1, 12)
        tests.append(h.case(h.ints(rng, n, -B, B) if rng.random() < 0.3 else [rng.choice([-B, B, 0]) for _ in range(n)]))
    for _ in range(14):
        n = rng.randint(30, 2000)
        t = n // 3
        a, b = rng.sample(range(-B, B), 2)
        opts = [[(a, t + 1)], [(a, t)], [(a, t + 1), (b, t + 1)], [(a, t), (b, t + 1)], [(a, t), (b, t)], []]
        tests.append(h.case(planted(rng, n, rng.choice(opts), -50, 50)))
    n = 10 ** 5
    t = n // 3
    tests.append(h.stress(h.case(planted(rng, n, [(-7, t + 1), (13, t + 1)], -999, 999))))
    tests.append(h.stress(h.case(planted(rng, n, [(500, t), (-500, t)], -999, 999))))
    tests.append(h.stress(h.case(planted(rng, n, [(42, t + 1)], -999, 999))))
    return tests
