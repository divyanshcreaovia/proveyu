def generate(rng, h):
    def flights(n, m, lo=1, hi=10**4):
        return h.weighted(rng, h.edges(rng, n, m, directed=True), lo, hi)

    tests = [h.case(2, [[0, 1, 5]], 0, 1, 0), h.case(2, [[0, 1, 5]], 1, 0, 1), h.case(2, h.rows([]), 0, 1, 0),
             h.case(3, [[0, 1, 1], [1, 2, 1], [0, 2, 5]], 0, 2, 0), h.case(3, [[0, 1, 1], [1, 2, 1], [0, 2, 5]], 0, 2, 1),
             h.case(4, [[0, 1, 1], [1, 2, 1], [2, 3, 1], [0, 3, 10]], 0, 3, 1),
             h.case(4, [[0, 1, 1], [1, 2, 1], [2, 3, 1], [0, 3, 10]], 0, 3, 2),
             h.case(4, [[0, 1, 100], [1, 3, 600], [0, 2, 100], [2, 1, 100], [2, 3, 200]], 0, 3, 1),
             h.case(5, [[0, 1, 10000], [1, 2, 10000], [2, 3, 10000], [3, 4, 10000]], 0, 4, 4),
             h.case(3, [[1, 0, 3], [2, 1, 3]], 0, 2, 2)]
    for _ in range(35):
        n = rng.randint(2, 7)
        m = rng.randint(0, n * (n - 1))
        s, d = rng.sample(range(n), 2)
        tests.append(h.case(n, h.rows(flights(n, m, 1, rng.choice([10, 100, 10**4]))), s, d, rng.randint(0, n - 1)))
    for _ in range(10):
        n = rng.randint(8, 12)
        m = rng.randint(n, 3 * n)
        s, d = rng.sample(range(n), 2)
        tests.append(h.case(n, flights(n, m, 1, 50), s, d, rng.randint(0, 4)))
    for _ in range(6):
        n = rng.randint(20, 100)
        m = rng.randint(n, 6 * n)
        s, d = rng.sample(range(n), 2)
        tests.append(h.case(n, flights(n, m), s, d, rng.randint(0, n - 1)))
    # a long cheap chain 0 -> 1 -> ... -> 99 against expensive shortcuts
    chain = [[i, i + 1, 1] for i in range(99)] + [[i, 99, 9000 + i] for i in range(0, 98, 3)]
    tests.append(h.case(100, chain, 0, 99, 98))
    tests.append(h.case(100, chain, 0, 99, 50))
    tests.append(h.case(100, chain, 0, 99, 100))
    n = 100
    tests.append(h.stress(h.case(n, flights(n, n * (n - 1)), 0, 99, 99)))
    tests.append(h.stress(h.case(n, flights(n, n * (n - 1), 1, 3), 5, 7, 60)))
    dense = [[u, v, (1 if v == u + 1 else 10**4)] for u in range(n) for v in range(n) if u != v]
    tests.append(h.stress(h.case(n, dense, 0, 99, 99)))
    return tests
