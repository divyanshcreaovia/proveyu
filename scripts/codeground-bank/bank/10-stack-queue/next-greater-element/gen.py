V = 10 ** 4


def generate(rng, h):
    tests = [h.case(v) for v in [[V], [-V, V], [V, -V], [1, 1], [2, 1, 2], [1, 2, 3, 4, 5], [5, 4, 3, 2, 1],
                                 [3, 3, 3, 4], [4, 3, 3, 3], [1, 5, 2, 4, 3, 6], [-V, -V, V, V], [2, 7, 1, 8, 2, 8]]]
    for _ in range(28):
        n = rng.randint(1, 10)
        tests.append(h.case(h.ints(rng, n, *rng.choice([(-5, 5), (-V, V), (0, 2)]))))
    for _ in range(10):
        n = rng.randint(100, 3000)
        tests.append(h.case(rng.choice([h.ints(rng, n, -V, V), h.sorted_ints(rng, n, -V, V)[::-1], h.ints(rng, n, 0, 9)])))
    n = 10 ** 5
    # non-increasing: every naive scan runs to the end
    tests.append(h.stress(h.case(h.sorted_ints(rng, n, -V, V)[::-1])))
    tests.append(h.stress(h.case(h.ints(rng, n, -99, 99))))
    return tests
