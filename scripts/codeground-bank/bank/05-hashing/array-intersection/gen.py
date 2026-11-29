def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([1], [1]), h.case([1], [2]), h.case([-B, B], [B, -B]), h.case([B, B, B], [B]), h.case([1, 2, 3], [4, 5, 6]),
             h.case([0, 0, 0], [0, 0]), h.case([5, 4, 3, 2, 1], [1, 2, 3, 4, 5]), h.case([-3, -2, -1], [-1, -5, -3]),
             h.case([2, 2, 2, 1], [3, 3, 2])]
    for _ in range(36):
        lo = rng.choice([3, 10, B])
        tests.append(h.case(h.ints(rng, rng.randint(1, 10), -lo, lo), h.ints(rng, rng.randint(1, 10), -lo, lo)))
    for _ in range(12):
        lo = rng.choice([100, 5000, B])
        tests.append(h.case(h.ints(rng, rng.randint(100, 3000), -lo, lo), h.ints(rng, rng.randint(100, 3000), -lo, lo)))
    n = 45000
    tests.append(h.stress(h.case(h.ints(rng, n, 0, 99999), h.ints(rng, n, 0, 99999))))
    tests.append(h.stress(h.case(h.distinct(rng, 20000, -B, B), h.distinct(rng, 20000, -B, B))))
    tests.append(h.stress(h.case(h.perm(rng, 30000), h.perm(rng, 30000))))
    return tests
