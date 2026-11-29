def generate(rng, h):
    R = h.rows

    def rand_edges(n, m, hi, loops=True):
        return [[rng.randrange(n), rng.randrange(n), rng.randint(0, hi)] for _ in range(m)] if loops else \
            h.weighted(rng, h.edges(rng, n, m, directed=True), 0, hi)

    tests = [h.case(1, R([]), 0), h.case(1, [[0, 0, 5]], 0), h.case(2, R([]), 1), h.case(2, [[0, 1, 10000]], 0),
             h.case(2, [[0, 1, 7], [0, 1, 3]], 0), h.case(3, [[0, 1, 0], [1, 2, 0]], 0),
             h.case(4, [[0, 1, 1], [1, 2, 1], [2, 3, 1], [0, 3, 2]], 0), h.case(4, [[3, 2, 1], [2, 1, 1], [1, 0, 1]], 0),
             h.case(4, [[3, 2, 1], [2, 1, 1], [1, 0, 1]], 3), h.case(5, [[0, 1, 10], [0, 2, 1], [2, 3, 1], [3, 1, 1], [1, 4, 1]], 0)]
    for _ in range(30):
        n = rng.randint(1, 9)
        m = rng.randint(0, 3 * n)
        tests.append(h.case(n, R(rand_edges(n, m, rng.choice([0, 5, 100, 10000]), rng.random() < 0.5)), rng.randrange(n)))
    for _ in range(10):
        n = rng.randint(10, 300)
        m = rng.randint(0, 4 * n)
        tests.append(h.case(n, R(rand_edges(n, m, 10000, False)), rng.randrange(n)))
    n = 30000
    chain = [[i, i + 1, rng.randint(0, 10000)] for i in range(n - 1)][::-1] + [[0, n - 1, 10000]]
    tests.append(h.stress(h.case(n, chain, 0)))
    tests.append(h.stress(h.case(n, rand_edges(n, 30000, 10000, False), rng.randrange(n))))
    tests.append(h.stress(h.case(10000, h.weighted(rng, h.connected_edges(rng, 10000, 15000), 0, 10000) +
                                 [[v, u, w] for u, v, w in h.weighted(rng, h.tree_edges(rng, 10000), 0, 10000)], 0)))
    return tests
