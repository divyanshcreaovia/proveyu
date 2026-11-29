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


def _chain(rng, m, side, lo, hi):
    root = cur = [rng.randint(lo, hi), None, None]
    for _ in range(m - 1):
        cur[side] = [rng.randint(lo, hi), None, None]
        cur = cur[side]
    return root


def _cross(rng, m, lo, hi):
    """The root's left child has a long right chain that crosses under the root's right chain (and the mirror)."""
    return [rng.randint(lo, hi), _chain(rng, m, 2, lo, hi), _chain(rng, m, 1, lo, hi)]


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1])), h.case(t([20, 8, 22, 5, 3, 4, 25, None, None, 10, 14])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3])),
             h.case(t([1, 2, 3, None, 4, None, None, None, 5, None, 6])), h.case(t([1, 2, 3, 4, 5, 6, 7])),
             h.case(t([1, 2, 3, None, 4, 5])), h.case(t([10, 20, 30, 40, 60, 90, 100])),
             h.case(t([0, 1000, 0, None, 1000, 1000])), h.case(t(_lvl(_cross(rng, 5, 0, 1000))))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, 0, 1000)))
    for _ in range(22):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), 0, 1000)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(10, 40), 0, 1000, shape=shape)))
    tests.append(h.case(t(_lvl(_cross(rng, 30, 0, 1000)))))
    for _ in range(8):
        tests.append(h.case(h.random_tree(rng, rng.randint(40, 3000), 0, 1000)))
    tests.append(h.stress(h.case(h.random_tree(rng, 50000, 0, 1000))))
    tests.append(h.stress(h.case(h.random_tree(rng, 50000, 0, 1000, shape="complete"))))
    tests.append(h.stress(h.case(t(_lvl(_cross(rng, 2500, 0, 1000))))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, 0, 1000, shape="zigzag"))))
    return tests
