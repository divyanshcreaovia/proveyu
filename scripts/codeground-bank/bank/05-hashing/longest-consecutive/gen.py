def generate(rng, h):
    B = 10 ** 9
    tests = [h.case([5]), h.case([B, -B]), h.case([B - 1, B]), h.case([-B, -B + 1, -B + 2]), h.case([7, 7, 7, 7]),
             h.case(list(range(10))), h.case(list(range(10, 0, -1))), h.case([1, 3, 5, 7, 9]), h.case([2, 1, 4, 3, 6, 5]),
             h.case([0, -1, 1, -2, 2, 10, 11]), h.case([5, 6, 1, 2, 3])]
    for _ in range(36):
        n = rng.randint(1, 10)
        lo = rng.choice([5, 10, 30])
        tests.append(h.case(h.ints(rng, n, -lo, lo)))
    for _ in range(10):
        n = rng.randint(100, 3000)
        lo = rng.choice([n, 3 * n, B])
        tests.append(h.case(h.ints(rng, n, -lo, lo)))
    n = 90000
    tests.append(h.stress(h.case(h.perm(rng, n, 0))))                    # one run of 9 x 10^4 values
    tests.append(h.stress(h.case(h.distinct(rng, 40000, -B, B))))
    v = [x for x in range(30000) for _ in range(3)]
    rng.shuffle(v)
    tests.append(h.stress(h.case(v)))
    return tests
