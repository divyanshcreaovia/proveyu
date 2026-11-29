def generate(rng, h):
    def clique(nodes):
        return [[a, b] for i, a in enumerate(nodes) for b in nodes[i + 1:]]

    def shuffled(n, es):
        p = list(range(n))
        rng.shuffle(p)
        out = [[p[u], p[v]] if rng.random() < 0.5 else [p[v], p[u]] for u, v in es]
        rng.shuffle(out)
        return h.rows(out)

    cycle5 = [[i, (i + 1) % 5] for i in range(5)]
    tests = [h.case(2, h.rows([[0, 1]]), 1), h.case(2, h.rows([[0, 1]]), 2), h.case(3, h.rows([]), 1),
             h.case(3, h.rows(clique([0, 1, 2])), 2), h.case(3, h.rows(clique([0, 1, 2])), 3),
             h.case(5, h.rows(cycle5), 2), h.case(5, h.rows(cycle5), 3), h.case(6, h.rows([[i, (i + 1) % 6] for i in range(6)]), 2),
             h.case(4, h.rows(clique([0, 1, 2, 3])), 3), h.case(4, h.rows(clique([0, 1, 2, 3])), 4),
             h.case(10, h.rows([]), 1), h.case(10, h.rows([[i, i + 1] for i in range(9)]), 2),
             h.case(10, h.rows([[i, i + 1] for i in range(9)] + [[9, 0]]), 2),
             h.case(5, h.rows(clique(list(range(5)))), 5), h.case(5, h.rows(clique(list(range(5)))), 4),
             # the Petersen graph needs 3 colors
             h.case(10, h.rows([[i, (i + 1) % 5] for i in range(5)] + [[i, i + 5] for i in range(5)] +
                               [[5 + i, 5 + (i + 2) % 5] for i in range(5)]), 2),
             h.case(10, h.rows([[i, (i + 1) % 5] for i in range(5)] + [[i, i + 5] for i in range(5)] +
                               [[5 + i, 5 + (i + 2) % 5] for i in range(5)]), 3)]
    # small random graphs where trying every coloring stays cheap (min(m, n)^n <= 20000)
    while len(tests) < 60:
        n = rng.randint(1, 10)
        m = rng.randint(1, 10)
        if min(m, n) ** n > 20000:
            continue
        es = h.edges(rng, n, rng.randint(0, n * (n - 1) // 2), base=0) if n > 1 else []
        tests.append(h.case(n, h.rows(es), m))
    tests.append(h.stress(h.case(10, shuffled(10, clique(list(range(10)))), 9)))           # K10 with 9 colors
    tests.append(h.stress(h.case(10, shuffled(10, clique(list(range(1, 10)))), 8)))        # K9 plus a free node, 8 colors
    k10 = [e for e in clique(list(range(10))) if e != [0, 1]]
    tests.append(h.stress(h.case(10, shuffled(10, k10), 8)))                                # K10 minus an edge needs 9
    tests.append(h.stress(h.case(10, shuffled(10, k10), 9)))
    return tests
