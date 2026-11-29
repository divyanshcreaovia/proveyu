def generate(rng, h):
    R = h.rows

    def relabel(n, es):
        p = h.perm(rng, n, 0)
        out = [[p[u], p[v]] if rng.random() < 0.5 else [p[v], p[u]] for u, v in es]
        rng.shuffle(out)
        return out

    def blobs(n, m, k):
        # k groups joined in a tree by single edges (the bridges), extra edges only inside groups
        grp = [i * k // n for i in range(n)]
        es = h.tree_edges(rng, n)
        seen = {(min(u, v), max(u, v)) for u, v in es}
        tries = 0
        while len(es) < m and tries < 20 * m:
            tries += 1
            u, v = rng.randrange(n), rng.randrange(n)
            if u != v and grp[u] == grp[v] and (min(u, v), max(u, v)) not in seen:
                seen.add((min(u, v), max(u, v)))
                es.append([u, v])
        return relabel(n, es)

    tests = [h.case(1, R([])), h.case(2, [[0, 1]]), h.case(3, [[0, 1], [1, 2], [2, 0]]), h.case(4, [[0, 1], [2, 3]]),
             h.case(4, [[0, 1], [1, 2], [2, 0], [2, 3]]), h.case(6, [[0, 1], [1, 2], [2, 0], [3, 4], [4, 5], [5, 3], [2, 3]]),
             h.case(5, [[0, 1], [1, 2], [2, 3], [3, 4]]), h.case(5, [[0, 1], [0, 2], [0, 3], [0, 4]]),
             h.case(5, R([]))]
    for _ in range(30):
        n = rng.randint(1, 9)
        m = rng.randint(0, min(n * (n - 1) // 2, 2 * n))
        tests.append(h.case(n, R(h.edges(rng, n, m))))
    for _ in range(10):
        n = rng.randint(10, 200)
        tests.append(h.case(n, R(blobs(n, rng.randint(n, 3 * n), rng.randint(1, n)) if rng.random() < 0.6 else
                                 h.edges(rng, n, rng.randint(0, 2 * n)))))
    n = 5000
    tests.append(h.stress(h.case(n, relabel(n, [[i, i + 1] for i in range(n - 1)]))))
    tests.append(h.stress(h.case(n, blobs(n, 40000, 500))))
    tests.append(h.stress(h.case(n, relabel(n, h.connected_edges(rng, n, 40000)))))
    tests.append(h.stress(h.case(n, relabel(n, h.edges(rng, n, 6000)))))
    return tests
