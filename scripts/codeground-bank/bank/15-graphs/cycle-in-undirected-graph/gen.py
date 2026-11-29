def forest(rng, n, k):
    """a random forest on n nodes with n - k edges (k trees), random labels and directions"""
    lab = list(range(n))
    rng.shuffle(lab)
    e = []
    for i in range(1, n):
        if i < k:
            continue
        p = rng.randrange(i)
        e.append([lab[p], lab[i]] if rng.random() < 0.5 else [lab[i], lab[p]])
    return e


def add_cycle_edge(rng, n, e):
    have = {(min(u, v), max(u, v)) for u, v in e}
    adj = [[] for _ in range(n)]
    for u, v in e:
        adj[u].append(v)
        adj[v].append(u)
    for _ in range(1000):
        u = rng.randrange(n)
        # a node in the same tree at distance >= 2
        seen, frontier, d = {u}, [u], 0
        cands = []
        while frontier and d < rng.randint(2, 50):
            nxt = []
            for x in frontier:
                for y in adj[x]:
                    if y not in seen:
                        seen.add(y)
                        nxt.append(y)
            frontier, d = nxt, d + 1
            if d >= 2:
                cands = frontier or cands
        if cands:
            v = rng.choice(cands)
            if (min(u, v), max(u, v)) not in have:
                return e + [[u, v]]
    return None


def generate(rng, h):
    R = h.rows
    tests = [h.case(3, R([[0, 1], [1, 2], [2, 0]])), h.case(4, R([[0, 1], [1, 2], [2, 3]])), h.case(2, R([[1, 0]])),
             h.case(4, R([[0, 1], [2, 3], [3, 1], [0, 2]])), h.case(6, R([[0, 1], [1, 2], [3, 4], [4, 5], [5, 3]])),
             h.case(5, R([[i, j] for i in range(5) for j in range(i + 1, 5)])), h.case(5, R([[0, 1], [0, 2], [0, 3], [0, 4]])),
             h.case(7, R([[0, 1], [2, 3], [4, 5]]))]
    for i in range(30):
        n = rng.randint(2, 10) if i < 22 else rng.randint(50, 600)
        e = forest(rng, n, rng.randint(1, max(1, n // 3)))
        if rng.random() < 0.5:
            e = add_cycle_edge(rng, n, e) or e
        elif rng.random() < 0.3 and n >= 3:
            e = h.edges(rng, n, rng.randint(n, min(2 * n, n * (n - 1) // 2)))
        rng.shuffle(e)
        tests.append(h.case(n, R(e)))
    for _ in range(8):
        n = rng.randint(3, 10)
        tests.append(h.case(n, R(h.edges(rng, n, rng.randint(0, n * (n - 1) // 2)))))
    n = 40000
    e = forest(rng, n, 1)  # one big tree: no cycle
    rng.shuffle(e)
    tests.append(h.stress(h.case(n, R(e))))
    lab = list(range(n))
    rng.shuffle(lab)
    e = [[lab[i], lab[i + 1]] for i in range(n - 1)]
    rng.shuffle(e)
    e.append([lab[0], lab[n - 1]])  # a path closed into one long cycle by the last edge
    tests.append(h.stress(h.case(n, R(e))))
    e = forest(rng, n, 500)
    rng.shuffle(e)
    tests.append(h.stress(h.case(n, R(e))))
    return tests
