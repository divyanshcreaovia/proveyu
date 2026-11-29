def generate(rng, h):
    def blocks(r, c, k, p_noise):
        """Zeros with noise plus k random all-1 rectangles."""
        g = h.grid(rng, r, c, p_noise)
        for _ in range(k):
            a, b = sorted(rng.sample(range(r + 1), 2)) if r > 1 else (0, 1)
            x, y = sorted(rng.sample(range(c + 1), 2)) if c > 1 else (0, 1)
            for i in range(a, b):
                for j in range(x, y):
                    g[i][j] = 1
        return g

    tests = [h.case([[0]]), h.case([[1]]), h.case([[0, 0], [0, 0]]), h.case([[1, 1, 1, 1, 1]]), h.case([[1], [1], [1]]),
             h.case([[1, 0, 1, 1, 1]]), h.case([[1], [0], [1], [1]]), h.case([[0, 1], [1, 1]]),
             h.case([[1, 1, 0], [1, 1, 0], [0, 1, 1]]), h.case([[1, 1, 1], [1, 0, 1], [1, 1, 1]]),
             h.case([[0, 1, 1, 0], [1, 1, 1, 1], [1, 1, 1, 1], [0, 1, 1, 0]]),
             h.case([[1] * 6 for _ in range(4)])]
    for _ in range(30):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(h.grid(rng, r, c, rng.choice([0.3, 0.6, 0.8, 0.95]))))
    for _ in range(8):
        r, c = rng.randint(10, 30), rng.randint(10, 30)
        tests.append(h.case(blocks(r, c, rng.randint(1, 4), rng.choice([0.2, 0.5]))))
    for _ in range(4):
        r, c = rng.randint(10, 30), rng.randint(10, 30)
        tests.append(h.case(h.grid(rng, r, c, rng.choice([0.7, 0.9]))))
    tests.append(h.case([[1] * 200]))
    tests.append(h.case([[1] for _ in range(200)]))
    tests.append(h.stress(h.case([[1] * 200 for _ in range(200)])))
    tests.append(h.stress(h.case(h.grid(rng, 200, 200, 0.97))))
    tests.append(h.stress(h.case(blocks(200, 200, 6, 0.6))))
    tests.append(h.stress(h.case([[1 if (i + j) % 199 else 0 for j in range(200)] for i in range(200)])))
    return tests
