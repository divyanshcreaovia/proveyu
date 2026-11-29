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


def _mirror(root):
    if root is None:
        return None
    copy = [root[0], None, None]
    st = [(root, copy)]
    while st:
        a, b = st.pop()
        if a[1]:
            b[2] = [a[1][0], None, None]
            st.append((a[1], b[2]))
        if a[2]:
            b[1] = [a[2][0], None, None]
            st.append((a[2], b[1]))
    return copy


def _sym(rng, h, k, lo, hi, shape="random", broken=False):
    """A symmetric tree of 2k + 1 nodes; broken: one half changed in one way (no longer symmetric, almost always)."""
    half = _parse(h.random_tree(rng, k, lo, hi, shape=shape))
    other = _mirror(half)
    if broken:
        if half is None:
            other = [rng.randint(lo, hi), None, None]
        else:
            _change(rng, other if rng.random() < 0.5 else half, lo, hi)
    return h.tree(_lvl([rng.randint(lo, hi), half, other]))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([5])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 2])), h.case(t([1, 2, 3])),
             h.case(t([1, 2, 2, 3, 4, 4, 3])), h.case(t([1, 2, 2, None, 3, None, 3])), h.case(t([1, 2, 2, 3, None, None, 3])),
             h.case(t([0, 0, 0, 0, None, 0])), h.case(t([1, 2, 2, 2, None, 2])), h.case(t([-100, 100, 100, -100, None, None, -100])),
             h.case(t([1, 2, 2, 3, 4, 4, 3, 5, None, None, 6, 6, None, None, 5]))]
    for _ in range(12):
        tests.append(h.case(_sym(rng, h, rng.randint(1, 5), 0, rng.choice((1, 3, 100)))))
    for _ in range(12):
        tests.append(h.case(_sym(rng, h, rng.randint(1, 5), 0, rng.choice((1, 3, 100)), broken=True)))
    for n in range(2, 9):
        tests.append(h.case(h.random_tree(rng, n, 0, 1)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(_sym(rng, h, rng.randint(10, 30), -100, 100, shape=shape)))
        tests.append(h.case(_sym(rng, h, rng.randint(10, 30), -100, 100, shape=shape, broken=True)))
    for _ in range(5):
        tests.append(h.case(_sym(rng, h, rng.randint(30, 300), -100, 100)))
        tests.append(h.case(_sym(rng, h, rng.randint(30, 300), -2, 2, broken=True)))
    tests.append(h.case(h.random_tree(rng, 300, 4, 4, shape="complete")))
    tests.append(h.stress(h.case(_sym(rng, h, 499, -100, 100))))
    tests.append(h.stress(h.case(_sym(rng, h, 499, 0, 0, shape="zigzag"))))
    tests.append(h.stress(h.case(_sym(rng, h, 499, -100, 100, shape="complete", broken=True))))
    return tests
