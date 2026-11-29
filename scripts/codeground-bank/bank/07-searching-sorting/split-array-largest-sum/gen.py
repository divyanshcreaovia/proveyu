V = 10**5


def generate(rng, h):
    tests = [h.case([0], 1), h.case([V], 1), h.case([0, 0, 0], 3), h.case([0, 0, 0], 1), h.case([1, 1, 1, 1], 4),
             h.case([1, 1, 1, 1], 3), h.case([V, 1, 1, 1, V], 2), h.case([V, 1, 1, 1, V], 3), h.case([1, 2, 3, 4, 5, 6, 7, 8, 9], 3),
             h.case([9, 8, 7, 6, 5, 4, 3, 2, 1], 4), h.case([0, 5, 0, 5, 0], 2), h.case([0, 0, 7, 0, 0], 5),
             h.case([10, 5, 13, 4, 8, 4, 5, 11, 14, 9, 16, 10, 20, 8], 8), h.case([V] * 6, 4)]
    for _ in range(30):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([3, 50, V])), rng.randint(1, n)))
    for _ in range(10):
        n = rng.randint(11, 60)
        tests.append(h.case(h.ints(rng, n, 0, rng.choice([10, V])), rng.choice([1, 2, rng.randint(1, n), n])))
    n = 10**4
    # a DP over (part, end, start) is about k * n^2 steps
    tests.append(h.stress(h.case(h.ints(rng, n, 0, V), 100)))
    tests.append(h.stress(h.case([V] * n, 5000)))
    tests.append(h.stress(h.case(h.ints(rng, n, 9 * 10**4, V), 37)))
    tests.append(h.stress(h.case(h.ints(rng, n, 0, V), n)))
    return tests
