def generate(rng, h):
    R = h.rows

    def clustered(n, m, groups):
        # nodes split into groups; edges inside a group make cycles, edges between groups go forward only
        g = [rng.randrange(groups) for _ in range(n)]
        seen, out = set(), []
        tries = 0
        while len(out) < m and tries < 50 * m + 100:
            tries += 1
            u, v = rng.randrange(n), rng.randrange(n)
            if u == v or (u, v) in seen or g[u] > g[v]:
                continue
            seen.add((u, v))
            out.append([u, v])
        return out

    tests = [h.case(1, R([])), h.case(2, [[0, 1]]), h.case(2, [[0, 1], [1, 0]]), h.case(3, [[0, 1], [1, 2], [2, 0]]),
             h.case(3, [[0, 1], [1, 2]]), h.case(4, [[0, 1], [1, 0], [2, 3], [3, 2]]),
             h.case(5, [[0, 1], [1, 2], [2, 0], [2, 3], [3, 4], [4, 3]]), h.case(6, [[0, 1], [1, 2], [2, 3], [3, 4], [4, 5], [5, 0]])]
    for _ in range(30):
        n = rng.randint(1, 9)
        m = rng.randint(0, min(n * (n - 1), 3 * n))
        tests.append(h.case(n, R(h.edges(rng, n, m, directed=True) if rng.random() < 0.5 else clustered(n, m, rng.randint(1, n)))))
    for _ in range(10):
        n = rng.randint(20, 300)
        tests.append(h.case(n, R(clustered(n, rng.randint(n, 4 * n), rng.randint(1, n)))))
    n = 5000
    cyc = [[i, (i + 1) % n] for i in range(n)]
    tests.append(h.stress(h.case(n, cyc)))  # one big cycle: the deepest DFS
    chain = [[i, i + 1] for i in range(n - 1)]
    seen = {(i, i + 1) for i in range(n - 1)}
    while len(chain) < 50000:
        a, b = sorted(rng.sample(range(n), 2))
        if (a, b) not in seen:
            seen.add((a, b))
            chain.append([a, b])
    rng.shuffle(chain)
    tests.append(h.stress(h.case(n, chain)))  # a DAG: 5000 components, long paths
    tests.append(h.stress(h.case(n, clustered(n, 50000, 300))))
    tests.append(h.stress(h.case(n, h.edges(rng, n, 50000, directed=True))))
    return tests
