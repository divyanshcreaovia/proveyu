def snake(n):
    g = [[0] * n for _ in range(n)]
    k = 0
    for j in range(1, n - 1, 2):
        gap = n - 1 if k % 2 == 0 else 0
        for i in range(n):
            if i != gap:
                g[i][j] = 1
        k += 1
    return g


def rand(rng, h, n, p):
    g = h.grid(rng, n, n, p)
    if rng.random() < 0.85:
        g[0][0] = g[n - 1][n - 1] = 0
    return g


def generate(rng, h):
    R = h.rows
    tests = [h.case(R([[1]])), h.case(R([[0, 1], [1, 0]])), h.case(R([[1, 0], [0, 0]])), h.case(R([[0, 0], [0, 1]])),
             h.case(R([[0, 1], [1, 1]])), h.case(R([[0, 0, 0], [1, 1, 0], [1, 1, 0]])), h.case(R([[0, 1, 0], [1, 0, 1], [0, 1, 0]])),
             h.case(R([[0, 0, 0], [0, 0, 0], [0, 0, 0]])), h.case(R([[0, 1, 1], [1, 1, 1], [1, 1, 0]])), h.case(R(snake(7)))]
    for _ in range(26):
        n = rng.randint(2, 9)
        tests.append(h.case(R(rand(rng, h, n, rng.choice([0.2, 0.3, 0.4, 0.5])))))
    for _ in range(10):
        n = rng.randint(10, 40)
        tests.append(h.case(R(rand(rng, h, n, rng.choice([0.2, 0.3, 0.4])))))
    tests.append(h.case(R(snake(30))))
    n = 200
    tests.append(h.stress(h.case(R(snake(n)))))
    tests.append(h.stress(h.case(R([[0] * n for _ in range(n)]))))
    g = rand(rng, h, n, 0.35)
    g[0][0] = g[n - 1][n - 1] = 0
    tests.append(h.stress(h.case(R(g))))
    return tests
