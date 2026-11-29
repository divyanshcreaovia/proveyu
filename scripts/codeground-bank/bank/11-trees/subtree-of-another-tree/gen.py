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


def _change(rng, root, lo, hi):
    """Changes the tree in place in one way: a value, a missing leaf, an extra leaf, or a leaf moved to the other side."""
    nodes = _all(root)
    kinds = ["value", "add"] 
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
                    return root
        for n in nodes:
            for s in (1, 2):
                if n[s] is not None and n[s][1] is None and n[s][2] is None:
                    n[s] = None
                    return root
    else:
        n = rng.choice(parents)
        n[1], n[2] = n[2], n[1]
    return root


def _copy(root):
    c = [root[0], None, None]
    st = [(root, c)]
    while st:
        a, b = st.pop()
        for s in (1, 2):
            if a[s]:
                b[s] = [a[s][0], None, None]
                st.append((a[s], b[s]))
    return c


def _pick(rng, root, lo_size, hi_size):
    """A random node whose subtree size is in [lo_size, hi_size] (or the closest one), and that size."""
    nodes = _all(root)
    size = {}
    for n in reversed(nodes):
        size[id(n)] = 1 + sum(size[id(c)] for c in (n[1], n[2]) if c)
    ok = [n for n in nodes if lo_size <= size[id(n)] <= hi_size]
    if not ok:
        ok = [min(nodes, key=lambda n: abs(size[id(n)] - lo_size))]
    n = rng.choice(ok)
    return n, size[id(n)]


def _truncate(rng, sub):
    """Cut one leaf off a copy (the copy is then a 'prefix' of the subtree, not equal to it)."""
    c = _copy(sub)
    nodes = _all(c)
    if len(nodes) == 1:
        return None
    cands = [(n, s) for n in nodes for s in (1, 2) if n[s] and n[s][1] is None and n[s][2] is None]
    n, s = rng.choice(cands)
    n[s] = None
    return c


def _pair(rng, h, n, lo, hi, kind, shape="random", sub_max=1000):
    lv = h.random_tree(rng, n, lo, hi, shape=shape)
    root = _parse(lv)
    node, size = _pick(rng, root, 1, min(sub_max, max(1, n // rng.choice((1, 2, 4, 8)))))
    sub = _copy(node)
    if kind == "change":
        _change(rng, sub, lo, hi)
        if len(_all(sub)) > sub_max:
            sub = _copy(node)
            sub[0] = sub[0] + 1 if sub[0] < 100 else 99
    elif kind == "cut":
        sub = _truncate(rng, node) or [node[0] + 1 if node[0] < 100 else 99, None, None]
    return h.case(h.tree(lv), h.tree(_lvl(sub)))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1]), t([1])), h.case(t([1]), t([2])), h.case(t([1, 1]), t([1])), h.case(t([1]), t([1, 1])),
             h.case(t([3, 4, 5, 1, 2]), t([4, 1, 2])), h.case(t([3, 4, 5, 1, 2, None, None, None, None, 0]), t([4, 1, 2])),
             h.case(t([1, 2]), t([1, None, 2])), h.case(t([1, 1, None, 1]), t([1, 1])), h.case(t([1, 2, 3]), t([1, 2])),
             h.case(t([-100, 100, -100]), t([-100])), h.case(t([2, 2, 2, 2, None, 2, 2]), t([2, 2, 2])),
             h.case(t([12, 1, None, None, 2]), t([2]))]
    for kind in ("same", "change", "cut"):
        for _ in range(8):
            tests.append(_pair(rng, h, rng.randint(1, 12), 0, rng.choice((1, 2, 100)), kind))
    for _ in range(6):
        tests.append(h.case(h.random_tree(rng, rng.randint(1, 10), 0, 1), h.random_tree(rng, rng.randint(1, 4), 0, 1)))
    for shape in ("left", "zigzag", "complete"):
        for kind in ("same", "cut"):
            tests.append(_pair(rng, h, rng.randint(20, 60), 0, 1, kind, shape))
    for kind in ("same", "change", "cut"):
        for _ in range(3):
            tests.append(_pair(rng, h, rng.randint(50, 2000), -100, rng.choice((-99, 100)), kind))
    # largest: all values equal, so a naive matcher compares a long way at many nodes before it fails
    full = h.random_tree(rng, 2000, 0, 0, shape="complete")
    tests.append(h.stress(h.case(full, t(_lvl(_truncate(rng, _pick(rng, _parse(full), 600, 1000)[0]))))))
    path = h.random_tree(rng, 2000, 0, 0, shape="zigzag")
    tests.append(h.stress(h.case(path, h.random_tree(rng, 1000, 0, 0, shape="zigzag", values=[0] * 999 + [1]))))
    tests.append(h.stress(_pair(rng, h, 2000, -1, 1, "same")))
    return tests
