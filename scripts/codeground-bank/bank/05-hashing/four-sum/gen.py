def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([1], 1), h.case([1, 2, 3, 4], 10), h.case([1, 2, 3, 4], 11), h.case([B, B, B, B], B),
             h.case([-B, -B, -B, -B], -B), h.case([B, B, -B, -B, 0, 0], 0), h.case([0] * 10, 0), h.case([1] * 10, 4),
             h.case([-1, 0, 1, 2, -1, -4], -1), h.case([2, 1, 0, -1, -2, 3, -3], 0), h.case([5, 5, 5, 5, 5, 1], 16)]
    for _ in range(36):
        n = rng.randint(1, 12)
        lo = rng.choice([3, 10])
        tests.append(h.case(h.ints(rng, n, -lo, lo), rng.randint(-2 * lo, 2 * lo)))
    for _ in range(4):
        v = h.ints(rng, rng.randint(4, 12), -B, B)
        tests.append(h.case(v, max(-B, min(B, sum(rng.sample(v, 4))))))
    for _ in range(8):
        n = rng.randint(20, 60)
        lo = rng.choice([10, 50, 1000])
        tests.append(h.case(h.ints(rng, n, -lo, lo), rng.randint(-lo, lo)))
    n = 200
    tests.append(h.stress(h.case(h.ints(rng, n, -30, 30), 0)))          # many quadruplets, many repeated values
    tests.append(h.stress(h.case(h.distinct(rng, n, -1000, 1000), 17)))
    tests.append(h.stress(h.case([0] * n, 0)))
    tests.append(h.stress(h.case(h.ints(rng, n, -B, B), B)))
    return tests
