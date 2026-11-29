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


def _avl(rng, height, lo, hi, full=0.0):
    """A random height-balanced tree of exactly this height (nested [val, left, right]); full: chance of equal heights."""
    if height == 0:
        return None
    if height == 1:
        return [rng.randint(lo, hi), None, None]
    r = rng.random()
    if r < full:
        hl, hr = height - 1, height - 1
    elif r < full + (1 - full) / 2:
        hl, hr = height - 1, height - 2
    else:
        hl, hr = height - 2, height - 1
    return [rng.randint(lo, hi), _avl(rng, hl, lo, hi, full), _avl(rng, hr, lo, hi, full)]


def _nodes(root):
    out, st = [], [root]
    while st:
        n = st.pop()
        if n:
            out.append(n)
            st.append(n[1])
            st.append(n[2])
    return out


def _break(rng, root, lo, hi):
    """Hang a path of 2 new nodes under a leaf that has the smallest depth: the result is unbalanced (if the tree is not a path)."""
    best, q = None, [(root, 1)]
    leaves = []
    while q:
        n, d = q.pop()
        if n[1] is None and n[2] is None:
            leaves.append((d, n))
        for c in (n[1], n[2]):
            if c:
                q.append((c, d + 1))
    dmin = min(d for d, _ in leaves)
    leaf = rng.choice([n for d, n in leaves if d == dmin])
    side = rng.choice((1, 2))
    leaf[side] = [rng.randint(lo, hi), None, None]
    leaf[side][rng.choice((1, 2))] = [rng.randint(lo, hi), None, None]
    return root


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([])), h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, None, 3])),
             h.case(t([1, None, 2, None, 3])), h.case(t([1, 2, 3, 4])), h.case(t([1, 2, 2, 3, 3, None, None, 4, 4])),
             h.case(t([1, 2, 2, 3, None, None, 3, 4, None, None, 4])), h.case(t([-100, 100, 0, None, None, 5, 6]))]
    for _ in range(14):
        tests.append(h.case(t(_lvl(_avl(rng, rng.randint(2, 5), -100, 100, rng.random())))))
    for _ in range(10):
        tests.append(h.case(t(_lvl(_break(rng, _avl(rng, rng.randint(2, 5), -100, 100, rng.random()), -100, 100)))))
    for n in range(3, 11):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(4):
        tests.append(h.case(t(_lvl(_avl(rng, rng.randint(7, 11), -100, 100, rng.random() * 0.6)))))
        tests.append(h.case(t(_lvl(_break(rng, _avl(rng, rng.randint(7, 11), -100, 100, rng.random() * 0.6), -100, 100)))))
    for _ in range(5):
        tests.append(h.case(h.random_tree(rng, rng.randint(50, 1000), -100, 100)))
    tests.append(h.case(h.random_tree(rng, 1023, -100, 100, shape="complete")))
    tests.append(h.case(h.random_tree(rng, 40, -100, 100, shape="zigzag")))
    # largest: a Fibonacci-like (sparsest) balanced tree, a complete tree, the complete tree with one deep extra path, a path
    tests.append(h.stress(h.case(t(_lvl(_avl(rng, 17, -100, 100, 0.0))))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="complete"))))
    big = _avl(rng, 13, -100, 100, 0.85)
    while len(_nodes(big)) > 4998:
        big = _avl(rng, 13, -100, 100, 0.85)
    tests.append(h.stress(h.case(t(_lvl(_break(rng, big, -100, 100))))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="left"))))
    return tests
