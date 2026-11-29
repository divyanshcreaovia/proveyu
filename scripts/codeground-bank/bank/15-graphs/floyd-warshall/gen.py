def generate(rng, h):
    R = h.rows
    tests = [h.case(1, R([])), h.case(2, [[0, 1, 1000]]), h.case(2, [[0, 1, 5], [1, 0, 7]]),
             h.case(3, [[0, 1, 1], [1, 2, 1], [0, 2, 5]]), h.case(3, [[0, 1, 1], [1, 2, 1], [2, 0, 1]]),
             h.case(4, [[0, 1, 1000], [1, 2, 1000], [2, 3, 1000], [0, 3, 3001]]), h.case(5, R([])),
             h.case(4, [[1, 0, 2], [2, 0, 3], [3, 0, 4]])]
    for _ in range(30):
        n = rng.randint(1, 8)
        m = rng.randint(0, n * (n - 1))
        tests.append(h.case(n, R(h.weighted(rng, h.edges(rng, n, m, directed=True), 1, rng.choice([5, 30, 1000])))))
    for _ in range(10):
        n = rng.randint(10, 30)
        m = rng.randint(0, n * (n - 1) // rng.choice([1, 4, 20]))
        tests.append(h.case(n, R(h.weighted(rng, h.edges(rng, n, m, directed=True), 1, 1000))))
    n = 100
    chain = [[i, i + 1, 1000] for i in range(n - 1)]
    tests.append(h.case(n, chain))
    tests.append(h.stress(h.case(n, h.weighted(rng, h.edges(rng, n, n * (n - 1), directed=True), 1, 1000))))
    tests.append(h.stress(h.case(n, chain + [[i + 1, i, 1000] for i in range(n - 1)])))
    tests.append(h.stress(h.case(n, h.weighted(rng, h.edges(rng, n, 3000, directed=True), 1, 1000))))
    return tests
