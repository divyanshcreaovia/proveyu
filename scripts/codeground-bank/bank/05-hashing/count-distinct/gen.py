def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([5]), h.case([1, 1]), h.case([-B, B]), h.case([B, B, B]), h.case([-B, -B, 0]), h.case(list(range(1, 11))),
             h.case([0] * 9), h.case([3, -3, 3, -3, 0]), h.case([B, -B, B - 1, -B + 1]), h.case([7, 7, 8, 8, 9, 9, 7])]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo = rng.choice([3, 10, B])
        tests.append(h.case(h.ints(rng, n, -lo, lo)))
    for _ in range(12):
        n = rng.randint(100, 5000)
        lo = rng.choice([50, 1000, B])
        tests.append(h.case(h.ints(rng, n, -lo, lo)))
    tests.append(h.stress(h.case(h.ints(rng, 90000, 0, 99999))))
    tests.append(h.stress(h.case(h.distinct(rng, 40000, -B, B))))
    tests.append(h.stress(h.case([-7] * 100000)))
    return tests
