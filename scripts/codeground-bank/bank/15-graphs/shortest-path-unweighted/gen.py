def generate(rng, h):
    R = h.rows
    tests = [
        h.case(2, R([]), 1), h.case(3, R([[0, 1], [1, 2], [2, 0]]), 2), h.case(5, R([[0, 1], [1, 2], [2, 3], [3, 4]]), 4),
        h.case(5, R([[0, 1], [1, 2], [2, 3], [3, 4], [0, 4]]), 0), h.case(4, R([[0, 1], [2, 3]]), 2),
        h.case(5, R([[i, j] for i in range(5) for j in range(i + 1, 5)]), 3), h.case(6, R([[0, 5], [5, 4], [0, 1], [1, 2], [2, 3], [3, 4]]), 0),
    ]
    for _ in range(26):
        n = rng.randint(1, 10)
        m = rng.randint(0, n * (n - 1) // 2)
        tests.append(h.case(n, R(h.edges(rng, n, m)), rng.randrange(n)))
    for _ in range(12):
        n = rng.randint(50, 500)
        e = h.connected_edges(rng, n, rng.randint(n - 1, 2 * n)) if rng.random() < 0.5 else h.edges(rng, n, rng.randint(n // 2, 2 * n))
        rng.shuffle(e)
        tests.append(h.case(n, R(e), rng.randrange(n)))
    n = 40000
    # a long path whose edges are listed from the far end towards src (worst case for repeated relaxation)
    order = list(range(n))
    rng.shuffle(order)
    e = [[order[i], order[i + 1]] if rng.random() < 0.5 else [order[i + 1], order[i]] for i in range(n - 2, -1, -1)]
    tests.append(h.stress(h.case(n, R(e), order[0])))
    e = h.connected_edges(rng, n, n)
    rng.shuffle(e)
    tests.append(h.stress(h.case(n, R(e), rng.randrange(n))))
    e = h.edges(rng, n, n)
    tests.append(h.stress(h.case(n, R(e), rng.randrange(n))))
    return tests
