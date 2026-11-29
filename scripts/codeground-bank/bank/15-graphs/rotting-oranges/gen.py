def snake(r, c):
    g = [[0] * c for _ in range(r)]
    for i in range(r):
        if i % 2 == 0:
            g[i] = [1] * c
        else:
            g[i][c - 1 if i % 4 == 1 else 0] = 1
    g[0][0] = 2
    return g


def rand_grid(rng, r, c):
    p0, p2 = rng.choice([(0.1, 0.05), (0.2, 0.1), (0.3, 0.2), (0.05, 0.02)])
    return [[0 if x < p0 else 2 if x < p0 + p2 else 1 for x in (rng.random() for _ in range(c))] for _ in range(r)]


def generate(rng, h):
    R = h.rows
    tests = [h.case(R([[0]])), h.case(R([[1]])), h.case(R([[2]])), h.case(R([[2, 2], [2, 2]])), h.case(R([[0, 0, 0]])),
             h.case(R([[2, 1, 1], [1, 1, 0], [0, 1, 1]])), h.case(R([[2, 1, 1], [0, 1, 1], [1, 0, 1]])),
             h.case(R([[0, 2]])), h.case(R([[1, 1, 1, 1, 2, 1, 1, 1, 1]])), h.case(R([[2, 0, 1]]))]
    for _ in range(26):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(R(rand_grid(rng, r, c))))
    for _ in range(10):
        r, c = rng.randint(10, 40), rng.randint(10, 40)
        tests.append(h.case(R(rand_grid(rng, r, c))))
    tests.append(h.case(R(snake(21, 15))))
    n = 300
    tests.append(h.stress(h.case(R(snake(n, n)))))
    g = [[1] * n for _ in range(n)]
    g[n - 1][n - 1] = 2
    tests.append(h.stress(h.case(R(g))))
    g = [[1] * n for _ in range(n)]
    g[0][0] = 2
    g[n - 1][n - 1] = 0
    g[n - 2][n - 1] = 0
    g[n - 1][n - 2] = 0
    g[n - 1][n - 1] = 1  # one fresh orange cut off: the answer is -1
    tests.append(h.stress(h.case(R(g))))
    return tests
