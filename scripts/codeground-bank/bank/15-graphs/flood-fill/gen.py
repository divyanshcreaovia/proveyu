def snake(r, c, a, b):
    g = [[b] * c for _ in range(r)]
    for i in range(r):
        if i % 2 == 0:
            g[i] = [a] * c
        else:
            g[i][c - 1 if i % 4 == 1 else 0] = a
    return g


def generate(rng, h):
    R = h.rows
    tests = [
        h.case(R([[0]]), 0, 0, 0), h.case(R([[0]]), 0, 0, 65535), h.case(R([[7, 7], [7, 7]]), 1, 1, 7),
        h.case(R([[1, 1, 1], [1, 1, 0], [1, 0, 1]]), 1, 1, 2), h.case(R([[0, 0, 0], [0, 0, 0]]), 0, 0, 0),
        h.case(R([[5] * 6]), 0, 3, 9), h.case(R([[5], [5], [6], [5]]), 3, 0, 1),
        h.case(R([[1, 2, 1], [2, 1, 2], [1, 2, 1]]), 1, 1, 3),
        h.case(R([[65535, 0], [0, 65535]]), 0, 0, 0),
    ]
    for _ in range(25):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        k = rng.randint(1, 3)
        g = h.matrix(rng, r, c, 0, k)
        tests.append(h.case(R(g), rng.randrange(r), rng.randrange(c), rng.randint(0, k + 1)))
    for _ in range(12):
        r, c = rng.randint(10, 50), rng.randint(10, 50)
        g = h.matrix(rng, r, c, 0, rng.choice([1, 2]))
        tests.append(h.case(R(g), rng.randrange(r), rng.randrange(c), rng.randint(0, 65535)))
    tests.append(h.stress(h.case(R([[3] * 50 for _ in range(50)]), 49, 49, 4)))
    tests.append(h.stress(h.case(R(snake(50, 50, 1, 0)), 0, 0, 65535)))
    tests.append(h.stress(h.case(R(h.grid(rng, 50, 50, 0.6)), 25, 25, 2)))
    return tests
