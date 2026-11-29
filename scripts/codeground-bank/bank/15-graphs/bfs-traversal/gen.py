def path(rng, n, first=0):
    order = list(range(n))
    rng.shuffle(order)
    order.remove(first)
    order.insert(0, first)
    e = [[order[i], order[i + 1]] if rng.random() < 0.5 else [order[i + 1], order[i]] for i in range(n - 1)]
    rng.shuffle(e)
    return e


def generate(rng, h):
    R = h.rows
    tests = [
        h.case(1, R([])), h.case(3, R([[0, 1], [1, 2], [2, 0]])), h.case(5, R([[0, 4], [0, 3], [0, 2], [0, 1]])),
        h.case(5, R([[4, 0], [3, 0], [2, 1], [1, 4]])), h.case(4, R([[1, 2], [2, 3], [3, 1]])),
        h.case(5, R([[i, j] for i in range(5) for j in range(i + 1, 5)])), h.case(6, R(path(rng, 6))),
        h.case(7, R([[0, 6], [6, 5], [5, 1], [0, 2], [2, 1]])),
    ]
    for _ in range(26):
        n = rng.randint(2, 10)
        m = rng.randint(0, n * (n - 1) // 2)
        tests.append(h.case(n, R(h.edges(rng, n, m))))
    for _ in range(12):
        n = rng.randint(50, 500)
        kind = rng.random()
        if kind < 0.4:
            e = h.connected_edges(rng, n, rng.randint(n - 1, 2 * n))
        elif kind < 0.7:
            e = h.edges(rng, n, rng.randint(n // 2, 2 * n))
        else:
            e = path(rng, n)
        rng.shuffle(e)
        tests.append(h.case(n, R(e)))
    n = 40000
    e = h.connected_edges(rng, n, n)
    rng.shuffle(e)
    tests.append(h.stress(h.case(n, R(e))))
    tests.append(h.stress(h.case(n, R(path(rng, n)))))
    e = h.tree_edges(rng, n)
    rng.shuffle(e)
    tests.append(h.stress(h.case(n, R(e))))
    return tests
