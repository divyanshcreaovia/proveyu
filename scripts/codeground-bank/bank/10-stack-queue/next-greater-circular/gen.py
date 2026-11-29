V = 10 ** 4


def generate(rng, h):
    tests = [h.case(v) for v in [[V], [-V], [-V, V], [V, -V], [1, 1], [2, 1, 2], [1, 2, 3, 4, 5], [5, 4, 3, 2, 1],
                                 [3, 3, 3, 4], [4, 3, 3, 3], [1, 5, 2, 4, 3, 6], [6, 1, 5, 2, 4, 3], [7, 7, 7, 7, 7],
                                 [1, 3, 2, 3, 1]]]
    for _ in range(28):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, *rng.choice([(-5, 5), (-V, V), (0, 2)]))))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(rng.choice([h.ints(rng, n, -V, V), h.sorted_ints(rng, n, -V, V), h.ints(rng, n, 0, 9)])))
    n = 10 ** 5
    # all equal: every naive scan goes all the way around
    tests.append(h.stress(h.case([7] * n)))
    # the maximum first and then increasing: the answers for the tail wrap around
    tests.append(h.stress(h.case([V] + h.sorted_ints(rng, n - 1, -999, 999))))
    tests.append(h.stress(h.case(h.ints(rng, n, -99, 99))))
    return tests
