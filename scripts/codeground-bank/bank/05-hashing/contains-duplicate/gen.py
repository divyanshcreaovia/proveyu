def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([5]), h.case([1, 1]), h.case([-B, B]), h.case([B, B]), h.case([-B, -B, 0]), h.case(list(range(1, 11))),
             h.case(list(range(10, 0, -1))), h.case([3, 1, 2, 4, 5, 6, 3]), h.case([0] * 7), h.case([B, -B, B - 1, -B + 1]),
             h.case([2, 1, 2]), h.case([9, 8, 7, 6, 6])]
    for _ in range(34):
        n = rng.randint(1, 10)
        lo = rng.choice([5, 20, B])
        tests.append(h.case(h.ints(rng, n, -lo, lo)))
    for _ in range(10):
        n = rng.randint(100, 3000)
        v = h.distinct(rng, n, -B, B)
        if rng.random() < 0.6:
            v[rng.randrange(n)] = v[rng.randrange(n)]
        tests.append(h.case(v))
    n = 80000
    v = h.distinct(rng, n, 0, 99999)
    tests.append(h.stress(h.case(v)))                       # no duplicate: every pair has to be checked
    w = h.distinct(rng, n, 0, 99999)
    w[-1] = w[-2]                                            # the only duplicate is the last pair
    tests.append(h.stress(h.case(w)))
    tests.append(h.stress(h.case(h.distinct(rng, 40000, -B, B))))
    return tests
