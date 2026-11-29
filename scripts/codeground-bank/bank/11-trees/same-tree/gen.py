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


def _lvl(root):
    out, q, i = [], [root], 0
    while i < len(q):
        n = q[i]
        i += 1
        if n is None:
            out.append(None)
            continue
        out.append(n[0])
        q.append(n[1])
        q.append(n[2])
    while out and out[-1] is None:
        out.pop()
    return out


def _all(root):
    out, st = [], [root] if root else []
    while st:
        n = st.pop()
        out.append(n)
        st.extend(c for c in (n[1], n[2]) if c)
    return out


def _change(rng, lv, lo, hi):
    """A copy of the tree with one difference: a value, a missing leaf, an extra leaf, or a leaf moved to the other side."""
    root = _parse(lv)
    nodes = _all(root)
    kinds = ["value", "add"] if len(nodes) < 100 else ["value"]
    leaves = [n for n in nodes if n[1] is None and n[2] is None]
    parents = [n for n in nodes if (n[1] is None) != (n[2] is None) and (n[1] or n[2])[1] is None and (n[1] or n[2])[2] is None]
    if len(nodes) > 1:
        kinds.append("remove")
    if parents:
        kinds.append("move")
    kind = rng.choice(kinds)
    if kind == "value":
        n = rng.choice(nodes)
        n[0] = rng.choice([v for v in range(lo, hi + 1) if v != n[0]])
    elif kind == "add":
        n = rng.choice([n for n in nodes if n[1] is None or n[2] is None])
        n[rng.choice([s for s in (1, 2) if n[s] is None])] = [rng.randint(lo, hi), None, None]
    elif kind == "remove":
        for n in nodes:
            for s in (1, 2):
                if n[s] is not None and n[s] in leaves and rng.random() < 1.0 / len(leaves):
                    n[s] = None
                    return _lvl(root)
        for n in nodes:
            for s in (1, 2):
                if n[s] is not None and n[s][1] is None and n[s][2] is None:
                    n[s] = None
                    return _lvl(root)
    else:
        n = rng.choice(parents)
        n[1], n[2] = n[2], n[1]
    return _lvl(root)


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([]), t([1])), h.case(t([1]), t([])), h.case(t([1]), t([1])), h.case(t([1]), t([2])),
             h.case(t([1, 2]), t([1, None, 2])), h.case(t([1, 2, 3]), t([1, 3, 2])), h.case(t([1, 2, 1]), t([1, 1, 2])),
             h.case(t([-100, 100]), t([-100, 100])), h.case(t([0, 0, 0, 0]), t([0, 0, 0, None, 0])),
             h.case(t([1, 2, 3, 4, 5, 6, 7]), t([1, 2, 3, 4, 5, 6, 7]))]
    for _ in range(18):
        n, lo, hi = rng.randint(1, 10), 0, rng.choice((1, 3, 100))
        a = h.random_tree(rng, n, lo, hi)
        tests.append(h.case(a, a if rng.random() < 0.4 else t(_change(rng, a, lo, hi))))
    for _ in range(6):
        n = rng.randint(1, 8)
        tests.append(h.case(h.random_tree(rng, n, 0, 1), h.random_tree(rng, n, 0, 1)))
    for shape in ("left", "right", "zigzag", "complete"):
        a = h.random_tree(rng, rng.randint(20, 60), -100, 100, shape=shape)
        tests.append(h.case(a, a))
        tests.append(h.case(a, t(_change(rng, a, -100, 100))))
    for _ in range(10):
        n, hi = rng.randint(30, 100), rng.choice((2, 100))
        a = h.random_tree(rng, n, -hi, hi)
        tests.append(h.case(a, a if rng.random() < 0.5 else t(_change(rng, a, -hi, hi))))
    big = h.random_tree(rng, 100, -100, 100)
    tests.append(h.stress(h.case(big, big)))
    path = h.random_tree(rng, 100, 0, 0, shape="zigzag")
    tests.append(h.stress(h.case(path, t(_change(rng, path, 0, 1)))))
    full = h.random_tree(rng, 100, 7, 7, shape="complete")
    tests.append(h.stress(h.case(full, full)))
    return tests
