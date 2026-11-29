def generate(rng, h):
    def with_zero(g):
        if not any(0 in r for r in g):
            g[rng.randrange(len(g))][rng.randrange(len(g[0]))] = 0
        return g

    def one_zero(r, c, i, j):
        g = [[1] * c for _ in range(r)]
        g[i][j] = 0
        return g

    tests = [h.case([[0]]), h.case([[0, 0], [0, 0]]), h.case([[1, 0]]), h.case([[0], [1], [1], [1], [1]]),
             h.case(one_zero(3, 3, 1, 1)), h.case(one_zero(4, 5, 3, 4)), h.case(one_zero(1, 10, 0, 0)),
             h.case([[(i + j) % 2 for j in range(6)] for i in range(5)]),
             h.case([[1, 1, 1], [1, 1, 1], [1, 1, 0]])]
    for _ in range(30):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(with_zero(h.grid(rng, r, c, rng.choice([0.3, 0.6, 0.85, 0.95])))))
    for _ in range(12):
        r, c = rng.randint(10, 60), rng.randint(10, 60)
        tests.append(h.case(with_zero(h.grid(rng, r, c, rng.choice([0.5, 0.9, 0.99])))))
    tests.append(h.case(one_zero(60, 40, 0, 39)))
    tests.append(h.stress(h.case(one_zero(200, 200, 0, 0))))
    tests.append(h.stress(h.case(one_zero(200, 200, 100, 100))))
    tests.append(h.stress(h.case(with_zero(h.grid(rng, 200, 200, 0.999)))))
    return tests
