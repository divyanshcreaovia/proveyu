def generate(rng, h):
    tests = [h.case([[1, 1], [1, 1]]), h.case([[1, 0], [0, 1]]), h.case([[0, 1], [1, 1]]), h.case([[1, 1], [1, 0]]),
             h.case([[1, 0], [1, 1]]), h.case([[1, 1, 1], [1, 1, 1], [1, 1, 1]]), h.case([[0, 0, 0], [0, 0, 0], [0, 0, 0]]),
             h.case([[1, 1, 1], [0, 0, 1], [1, 1, 1]]), h.case([[1, 0, 1], [1, 0, 1], [1, 1, 1]]),
             h.case([[1, 1, 1, 1], [1, 1, 1, 1], [1, 1, 1, 1], [1, 1, 1, 1]]),
             h.case([[1, 0, 0, 0], [1, 1, 1, 1], [0, 0, 0, 1], [1, 1, 1, 1]])]
    for _ in range(30):
        n = rng.randint(2, 4)
        g = h.grid(rng, n, n, rng.choice([0.6, 0.75, 0.9]))
        g[0][0] = g[n - 1][n - 1] = 1 if rng.random() < 0.9 else g[0][0]
        tests.append(h.case(g))
    for _ in range(16):
        g = h.grid(rng, 5, 5, rng.choice([0.6, 0.7, 0.8]))
        g[0][0] = g[4][4] = 1
        tests.append(h.case(g))
    full = [[1] * 5 for _ in range(5)]
    tests.append(h.stress(h.case(full)))                 # 8512 paths, the most possible
    one = [r[:] for r in full]
    one[2][2] = 0
    tests.append(h.stress(h.case(one)))
    wall = [r[:] for r in full]
    wall[4][3] = wall[3][4] = 0                          # the target is walled off: the search tries every walk
    tests.append(h.stress(h.case(wall)))
    return tests
