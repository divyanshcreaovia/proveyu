INT_MAX = 2 ** 31 - 1


def count(g):
    c = len(g[0])
    dp = [0] * c
    dp[0] = 1
    for row in g:
        for j in range(c):
            if row[j]:
                dp[j] = 0
            elif j:
                dp[j] += dp[j - 1]
    return dp[-1]


def random_grid(rng, r, c, p):
    """A grid with obstacle density p whose answer fits in a 32-bit integer."""
    g = [[1 if rng.random() < p else 0 for _ in range(c)] for _ in range(r)]
    while count(g) > INT_MAX:
        g[rng.randrange(r)][rng.randrange(c)] = 1
    return g


def big_grid(rng, r, c, p, lo):
    """A grid with an answer between lo and 2^31 - 1: add obstacles in shrinking batches until the count fits."""
    while True:
        g = [[1 if rng.random() < p else 0 for _ in range(c)] for _ in range(r)]
        g[0][0] = g[r - 1][c - 1] = 0
        if count(g) > 0:
            break
    k, fails = 200, 0
    while True:
        batch = []
        while len(batch) < k:
            i, j = rng.randrange(r), rng.randrange(c)
            if g[i][j] or (i, j) in ((0, 0), (r - 1, c - 1)):
                continue
            g[i][j] = 1
            batch.append((i, j))
        v = count(g)
        if v > INT_MAX:
            continue
        if v >= lo:
            return g
        for i, j in batch:
            g[i][j] = 0
        if k == 1:
            fails += 1
            if fails > 1000:
                return g if count(g) <= INT_MAX else None
        k = max(1, k // 2)


def generate(rng, h):
    tests = [h.case([[0]]), h.case([[1]]), h.case([[0, 1]]), h.case([[0], [0]]), h.case([[1, 0], [0, 0]]),
             h.case([[0, 0], [0, 1]]), h.case([[0, 1], [1, 0]]), h.case([[0, 0, 0], [0, 1, 0], [0, 0, 0]]),
             h.case([[0] * 100]), h.case([[0]] * 100), h.case([[0] * 50 + [1] + [0] * 49]),
             h.case([[0] * 17 for _ in range(17)]), h.case([[0] * 10 for _ in range(10)])]
    for _ in range(30):
        r, c = rng.randint(1, 8), rng.randint(1, 8)
        tests.append(h.case(random_grid(rng, r, c, rng.choice([0.0, 0.1, 0.2, 0.3, 0.5]))))
    for _ in range(10):
        r, c = rng.randint(10, 40), rng.randint(10, 40)
        tests.append(h.case(big_grid(rng, r, c, rng.choice([0.1, 0.2, 0.3]), 1)))
    # the largest counts: a recursion that walks every path one by one never finishes
    tests.append(h.stress(h.case([[0] * 100 for _ in range(7)])))
    tests.append(h.stress(h.case([[0] * 7 for _ in range(100)])))
    tests.append(h.stress(h.case(big_grid(rng, 100, 100, 0.25, 10 ** 8))))
    blocked = [[0] * 100 for _ in range(100)]
    blocked[99][99] = 1  # no path, but the cells before the end have astronomically many
    tests.append(h.stress(h.case(blocked)))
    return tests
