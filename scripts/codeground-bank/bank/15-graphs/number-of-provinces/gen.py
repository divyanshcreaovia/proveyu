def generate(rng, h):
    R = h.rows
    tests = [h.case(4, R([[0, 1], [2, 3]])), h.case(4, R([[0, 1], [1, 2], [2, 3]])), h.case(5, R([[3, 4]])),
             h.case(6, R([[0, 5], [1, 4], [2, 3], [5, 1]])), h.case(4, R([[i, j] for i in range(4) for j in range(i + 1, 4)]))]
    for _ in range(32):
        n = rng.randint(3, 12)
        m = rng.randint(0, n * (n - 1) // 2)
        tests.append(h.case(n, R(h.edges(rng, n, min(m, rng.randint(0, n))))))
    for _ in range(12):
        n = rng.randint(30, 200)
        tests.append(h.case(n, R(h.edges(rng, n, rng.randint(0, 2 * n)))))
    # several dense components
    n = 200
    parts = [list(range(i, n, 5)) for i in range(5)]
    e = [[p[a], p[b]] for p in parts for a in range(len(p)) for b in range(a + 1, len(p)) if rng.random() < 0.3]
    rng.shuffle(e)
    tests.append(h.case(n, R(e)))
    tests.append(h.stress(h.case(n, R(h.edges(rng, n, 19900)))))
    order = list(range(n))
    rng.shuffle(order)
    tests.append(h.stress(h.case(n, R([[order[i], order[i + 1]] for i in range(n - 2, -1, -1)]))))
    tests.append(h.stress(h.case(n, R([]))))
    tests.append(h.stress(h.case(n, R(h.edges(rng, n, 150)))))
    return tests
