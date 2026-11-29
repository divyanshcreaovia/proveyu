def _parse(lv):
    if not lv:
        return None
    nodes = [None if v is None else [v, None, None] for v in lv]
    root, q, i, k = nodes[0], [nodes[0]], 1, 0
    while k < len(q) and i < len(nodes):
        n = q[k]
        k += 1
        for side in (1, 2):
            if i < len(nodes) and nodes[i] is not None:
                n[side] = nodes[i]
                q.append(nodes[i])
            i += 1
    return root


def _sums(lv):
    """(sums at leaves, sums at inner nodes) of root-to-node paths."""
    root = _parse(lv)
    leaf, inner = set(), set()
    st = [(root, root[0])] if root else []
    while st:
        n, s = st.pop()
        if n[1] is None and n[2] is None:
            leaf.add(s)
        else:
            inner.add(s)
        for c in (n[1], n[2]):
            if c:
                st.append((c, s + c[0]))
    return leaf, inner


def _target(rng, lv, kind):
    leaf, inner = _sums(lv)
    ok = lambda s: -1000 <= s <= 1000
    if kind == "yes":
        c = [s for s in leaf if ok(s)]
    elif kind == "inner":  # the sum of a path that stops before a leaf
        c = [s for s in inner - leaf if ok(s)]
    else:
        c = [s for s in range(-1000, 1001) if s not in leaf]
        c = rng.sample(c, 5)
    return rng.choice(c) if c else rng.randint(-1000, 1000)


def _case(rng, h, lv, kind):
    return h.case(h.tree(lv), _target(rng, lv, kind))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([]), 0), h.case(t([]), 5), h.case(t([1]), 1), h.case(t([1]), 0), h.case(t([1, 2]), 1),
             h.case(t([1, 2]), 3), h.case(t([1, 2, 3]), 4), h.case(t([0, 1, 1]), 1), h.case(t([-2, None, -3]), -5),
             h.case(t([5, 4, 8, 11, None, 13, 4, 7, 2, None, None, None, 1]), 22), h.case(t([1000, -1000, 1000]), 0),
             h.case(t([1, -1, None, 1, -1]), 0), h.case(t([-1000, -1000]), -1000)]
    kinds = ("yes", "inner", "no")
    for i in range(30):
        n = rng.randint(1, 12)
        hi = rng.choice((5, 50, 1000))
        tests.append(_case(rng, h, h.random_tree(rng, n, -hi, hi), kinds[i % 3]))
    for i, shape in enumerate(("left", "right", "zigzag", "complete")):
        tests.append(_case(rng, h, h.random_tree(rng, rng.randint(20, 60), -20, 20, shape=shape), kinds[i % 3]))
    for i in range(12):
        tests.append(_case(rng, h, h.random_tree(rng, rng.randint(50, 2000), -30, 30), kinds[i % 3]))
    # largest: no path matches (all leaves are visited), or the only match is the last leaf in DFS order
    tests.append(h.stress(_case(rng, h, h.random_tree(rng, 5000, -1000, 1000), "no")))
    tests.append(h.stress(_case(rng, h, h.random_tree(rng, 5000, -1, 1, shape="complete"), "inner")))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, 0, 0, shape="zigzag", values=[0] * 4999 + [7]), 7)))
    return tests
