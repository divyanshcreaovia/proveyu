def generate(rng, h):
    tests = [h.case(2, [[0, 1, 1000]]), h.case(2, [[1, 0, 1]]), h.case(3, [[0, 1, 5], [1, 2, 5], [0, 2, 5]]),
             h.case(4, [[0, 1, 1], [1, 2, 1], [2, 3, 1], [3, 0, 1], [0, 2, 1], [1, 3, 1]]),
             h.case(4, [[0, 1, 1000], [1, 2, 1000], [2, 3, 1000]]),
             h.case(5, [[0, 1, 1], [0, 2, 2], [0, 3, 3], [0, 4, 4], [1, 2, 10], [2, 3, 10], [3, 4, 10]]),
             h.case(4, [[0, 1, 10], [1, 2, 1], [2, 3, 10], [3, 0, 1], [0, 2, 5]])]
    for _ in range(30):
        n = rng.randint(2, 8)
        m = rng.randint(n - 1, n * (n - 1) // 2)
        tests.append(h.case(n, h.weighted(rng, h.connected_edges(rng, n, m), 1, rng.choice([3, 20, 1000]))))
    for _ in range(12):
        n = rng.randint(10, 100)
        m = rng.randint(n - 1, min(n * (n - 1) // 2, 6 * n))
        tests.append(h.case(n, h.weighted(rng, h.connected_edges(rng, n, m), 1, 1000)))
    tests.append(h.case(100, h.weighted(rng, h.connected_edges(rng, 100, 4950), 1, 1000)))
    tests.append(h.case(1000, h.weighted(rng, h.tree_edges(rng, 1000), 1, 1000)))
    tests.append(h.stress(h.case(1000, h.weighted(rng, h.connected_edges(rng, 1000, 30000), 1, 1000))))
    tests.append(h.stress(h.case(1000, h.weighted(rng, h.connected_edges(rng, 1000, 30000), 1000, 1000))))
    chain = [[i, i + 1, 1000] for i in range(999)]
    extra = h.weighted(rng, h.edges(rng, 1000, 29001), 1, 999)
    seen = {(i, i + 1) for i in range(999)}
    chain += [e for e in extra if (min(e[0], e[1]), max(e[0], e[1])) not in seen]
    tests.append(h.stress(h.case(1000, chain)))
    return tests
