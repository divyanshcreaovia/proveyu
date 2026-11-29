def _parents(lv):
    """Level order -> (values, parent index per node) for the non-null entries."""
    vals = [x for x in lv if x is not None]
    par = [-1] * len(vals)                  # nodes are numbered in level order
    k, q, h = 1, [0], 0
    while h < len(q) and k < len(lv):
        p = q[h]
        h += 1
        for _ in range(2):
            if k < len(lv):
                if lv[k] is not None:
                    c = len(q)
                    par[c] = p
                    q.append(c)
                k += 1
    return vals, par


def _pq(rng, lv, mode):
    vals, par = _parents(lv)
    n = len(vals)
    if mode == "same":
        a = rng.randrange(n)
        return vals[a], vals[a]
    if mode == "anc":                       # one is an ancestor of the other
        a = rng.randrange(n)
        b = a
        for _ in range(rng.randint(1, 50)):
            if par[b] >= 0:
                b = par[b]
        return (vals[a], vals[b]) if rng.random() < 0.5 else (vals[b], vals[a])
    if mode == "deep":                      # two of the deepest nodes
        depth = [0] * n
        for i in range(1, n):
            depth[i] = depth[par[i]] + 1
        order = sorted(range(n), key=lambda i: -depth[i])[:20]
        a, b = (rng.sample(order, 2) if len(order) >= 2 else (0, 0))
        return vals[a], vals[b]
    a, b = rng.sample(range(n), 2) if n >= 2 else (0, 0)
    return vals[a], vals[b]


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1]), 1, 1), h.case(t([1, 2]), 1, 2), h.case(t([1, 2]), 2, 2), h.case(t([1, 2, 3]), 2, 3),
             h.case(t([3, 5, 1, 6, 2, 0, 8, None, None, 7, 4]), 5, 1), h.case(t([3, 5, 1, 6, 2, 0, 8, None, None, 7, 4]), 5, 4),
             h.case(t([3, 5, 1, 6, 2, 0, 8, None, None, 7, 4]), 7, 6), h.case(t([3, 5, 1, 6, 2, 0, 8, None, None, 7, 4]), 8, 4),
             h.case(t([0, None, 100000, None, 7]), 7, 0), h.case(t([1, 2, None, 3, None, 4]), 4, 3)]
    modes = ("rand", "anc", "same", "deep", "rand")
    for i in range(30):
        n = rng.randint(2, 12)
        lv = h.random_tree(rng, n, values=h.distinct(rng, n, 0, 100))
        tests.append(h.case(lv, *_pq(rng, lv, modes[i % 5])))
    for i, shape in enumerate(("left", "right", "zigzag", "complete")):
        n = rng.randint(10, 60)
        lv = h.random_tree(rng, n, shape=shape, values=h.distinct(rng, n, 0, 100000))
        tests.append(h.case(lv, *_pq(rng, lv, modes[i])))
    for i in range(10):
        n = rng.randint(60, 3000)
        lv = h.random_tree(rng, n, values=h.distinct(rng, n, 0, 100000))
        tests.append(h.case(lv, *_pq(rng, lv, modes[i % 5])))
    lv = h.random_tree(rng, 30000, values=h.distinct(rng, 30000, 0, 100000))
    tests.append(h.stress(h.case(lv, *_pq(rng, lv, "deep"))))
    lv = h.random_tree(rng, 50000, shape="complete", values=h.distinct(rng, 50000, 0, 100000))
    tests.append(h.stress(h.case(lv, lv[-1], lv[-2])))
    vals = h.distinct(rng, 5000, 0, 100000)
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, shape="zigzag", values=vals), vals[-1], vals[-2])))
    return tests
