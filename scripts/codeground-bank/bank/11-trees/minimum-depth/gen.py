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


def _comb(rng, length, tooth, lo, hi):
    """A right path of `length` nodes; every path node except the last gets a left chain of `tooth` nodes."""
    root = cur = [rng.randint(lo, hi), None, None]
    for i in range(length):
        if i < length - 1:
            c = cur[1] = [rng.randint(lo, hi), None, None]
            for _ in range(tooth - 1):
                c[rng.choice((1, 2))] = [rng.randint(lo, hi), None, None]
                c = c[1] or c[2]
        if i < length - 1:
            cur[2] = [rng.randint(lo, hi), None, None]
            cur = cur[2]
    return root


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3])),
             h.case(t([3, 9, 20, None, None, 15, 7])), h.case(t([2, None, 3, None, 4, None, 5, None, 6])),
             h.case(t([1, 2, None, 3, None, 4])), h.case(t([1, 2, 3, 4, None, None, 5, 6, None, None, 7])),
             h.case(t([-100, 100, -100, None, 0])), h.case(t([0, 0, 0, 0, 0, 0, 0]))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(14):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(20, 60), -100, 100, shape=shape)))
    tests.append(h.case(t(_lvl(_comb(rng, 30, 3, -100, 100)))))
    tests.append(h.case(t(_lvl(_comb(rng, 8, 12, -100, 100)))))
    for _ in range(8):
        tests.append(h.case(h.random_tree(rng, rng.randint(100, 3000), -100, 100)))
    tests.append(h.stress(h.case(h.random_tree(rng, 50000, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 50000, -100, 100, shape="complete"))))
    tests.append(h.stress(h.case(t(_lvl(_comb(rng, 2500, 8, -100, 100))))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="zigzag"))))
    return tests
