def generate(rng, h):
    M = 10**6
    tests = [h.case([[5]]), h.case([[1, M]]), h.case([[M], [1]]), h.case([[7, 7], [7, 7]]),
             h.case([[1, 2, 2], [3, 8, 2], [5, 3, 5]]), h.case([[1, 2, 3], [3, 8, 4], [5, 3, 5]]),
             h.case([[1, 2, 1, 1, 1], [1, 2, 1, 2, 1], [1, 2, 1, 2, 1], [1, 2, 1, 2, 1], [1, 1, 1, 2, 1]]),
             h.case([[1, M, 1], [1, M, 1], [1, 1, 1]]), h.case([[M, 1], [1, M]])]
    for _ in range(30):
        r, c = rng.randint(1, 6), rng.randint(1, 6)
        hi = rng.choice([5, 30, M])
        tests.append(h.case(h.matrix(rng, r, c, 1, hi)))
    for _ in range(10):
        r, c = rng.randint(8, 25), rng.randint(8, 25)
        tests.append(h.case(h.matrix(rng, r, c, 1, rng.choice([100, M]))))
    # a snake: cheap corridors separated by high walls
    def snake(n):
        g = [[rng.randint(1, 1000) for _ in range(n)] for _ in range(n)]
        for i in range(1, n, 2):
            gap = n - 1 if i % 4 == 1 else 0
            for j in range(n):
                if j != gap:
                    g[i][j] = M - rng.randint(0, 1000)
        return g
    tests.append(h.case(snake(21)))
    big = h.matrix(rng, 200, 200, 1, M)
    big[199][199], big[198][199], big[199][198] = M, 1, 2   # the last cell is reached only by a huge step
    tests.append(h.stress(h.case(big)))
    tests.append(h.stress(h.case(h.matrix(rng, 200, 150, 1, M))))
    tests.append(h.stress(h.case(snake(200))))
    return tests
