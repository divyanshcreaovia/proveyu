def generate(rng, h):
    tests = [h.case([1], 1), h.case([500], 1), h.case([1, 2, 3, 4, 5, 6, 7, 8, 9, 10], 5), h.case([3, 2, 2, 4, 1, 4], 3),
             h.case([1, 2, 3, 1, 1], 4), h.case([7, 7, 7, 7], 4), h.case([7, 7, 7, 7], 3), h.case([7, 7, 7, 7], 1),
             h.case([1, 1, 1, 1, 500], 2), h.case([500, 1, 1, 1, 1], 2), h.case([1, 500, 1], 3), h.case([2, 2, 2, 2, 2, 2, 2], 2)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 1, rng.choice([5, 50, 500])), rng.randint(1, n)))
    for _ in range(4):
        n = rng.randint(11, 30)
        tests.append(h.case(h.ints(rng, n, 1, 500), rng.randint(1, 3)))
    for _ in range(8):
        n = rng.randint(30, 2000)
        tests.append(h.case(h.ints(rng, n, 1, 500), rng.choice([n, n // 2, rng.randint(n // 4, n)])))
    n = 5 * 10**4
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 500), 2)))
    tests.append(h.stress(h.case([500] * n, 3)))
    tests.append(h.stress(h.case(h.ints(rng, n, 400, 500), 7)))
    tests.append(h.stress(h.case(h.ints(rng, n, 1, 500), n // 3)))
    return tests
