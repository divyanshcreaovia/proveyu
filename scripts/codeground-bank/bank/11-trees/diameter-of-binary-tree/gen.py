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


def _arm(rng, k, side, lo, hi):
    """A path of k nodes; side 1 = always left, 2 = always right, 0 = random turns."""
    top = cur = None
    for _ in range(k):
        n = [rng.randint(lo, hi), None, None]
        if cur is None:
            top = n
        else:
            cur[side if side else rng.choice((1, 2))] = n
        cur = n
    return top


def _v(rng, a, b, lo, hi):
    """A node with a left arm of a nodes and a right arm of b nodes: the longest path is a + b edges."""
    return [rng.randint(lo, hi), _arm(rng, a, 0, lo, hi), _arm(rng, b, 0, lo, hi)]


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([])), h.case(t([1])), h.case(t([1, 2])), h.case(t([1, None, 2])), h.case(t([1, 2, 3, 4, 5])),
             h.case(t([1, 2, None, 3, 4, 5, None, None, 6])), h.case(t([1, 2, 3, 4, 5, None, None, 6, None, None, 7])),
             h.case(t([-100, 100, -100, 0, 0, 0, 0]))]
    # the longest path avoids the root: a "V" deep in the left subtree, a short right subtree
    for a, b in ((2, 2), (3, 1), (4, 4)):
        tests.append(h.case(t(_lvl([0, [1, _v(rng, a, b, -100, 100), None], [2, None, None]]))))
    for n in range(2, 14):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(12):
        tests.append(h.case(h.random_tree(rng, rng.randint(1, 10), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(20, 60), -100, 100, shape=shape)))
    for _ in range(12):
        tests.append(h.case(h.random_tree(rng, rng.randint(50, 2000), -100, 100)))
    for _ in range(3):
        a, b = rng.randint(10, 300), rng.randint(10, 300)
        tests.append(h.case(t(_lvl([0, [1, _v(rng, a, b, -100, 100), _arm(rng, 3, 0, -100, 100)], _arm(rng, 5, 0, -100, 100)]))))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -100, 100))))
    tests.append(h.stress(h.case(h.random_tree(rng, 10**4, -100, 100, shape="complete"))))
    tests.append(h.stress(h.case(t(_lvl([0, [1, _v(rng, 4990, 4990, -100, 100), None], [2, None, None]])))))
    tests.append(h.stress(h.case(h.random_tree(rng, 5000, -100, 100, shape="zigzag"))))
    return tests
