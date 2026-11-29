LIMIT = 2 ** 31 - 1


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


def _width(lv):
    """The answer for a level order list (exact positions, no overflow in Python)."""
    if not lv:
        return 0
    level, k, best = [0], 1, 1
    while level:
        best = max(best, level[-1] - level[0] + 1)
        nxt = []
        for p in level:
            for c in (2 * p, 2 * p + 1):
                if k < len(lv):
                    if lv[k] is not None:
                        nxt.append(c)
                    k += 1
        level = nxt
    return best


def _small(rng, n, lo, hi):
    """A random nested tree of n nodes."""
    if n == 0:
        return None
    root = [rng.randint(lo, hi), None, None]
    free = [(root, 1), (root, 2)]
    for _ in range(n - 1):
        j = rng.randrange(len(free))
        node, side = free[j]
        free[j] = free[-1]
        free.pop()
        node[side] = [rng.randint(lo, hi), None, None]
        free.append((node[side], 1))
        free.append((node[side], 2))
    return root


def _caterpillar(rng, length, p_hang, max_hang, lo, hi):
    """A path of random directions; small random subtrees hang on the free side of some path nodes."""
    root = cur = [rng.randint(lo, hi), None, None]
    count = 1
    for _ in range(length - 1):
        side = rng.choice((1, 2))
        if rng.random() < p_hang:
            sub = _small(rng, rng.randint(1, max_hang), lo, hi)
            cur[3 - side] = sub
        cur[side] = [rng.randint(lo, hi), None, None]
        cur = cur[side]
    return root, cur


def _count(root):
    c, st = 0, [root]
    while st:
        n = st.pop()
        if n:
            c += 1
            st.append(n[1])
            st.append(n[2])
    return c


def _arms(rng, left_dirs, right_dirs, lo, hi):
    """The root with a left arm and a right arm; dirs: 1 = left, 2 = right for each step below the first child."""
    root = [rng.randint(lo, hi), None, None]
    ends = []
    for first, dirs in ((1, left_dirs), (2, right_dirs)):
        cur = root[first] = [rng.randint(lo, hi), None, None]
        for d in dirs:
            cur[d] = [rng.randint(lo, hi), None, None]
            cur = cur[d]
        ends.append(cur)
    return root, ends


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([])), h.case(t([1])), h.case(t([1, 3, 2, 5, 3, None, 9])), h.case(t([1, 3, 2, 5, None, None, 9, 6, None, 7])),
             h.case(t([1, 3, 2, 5])), h.case(t([1, 2, 3, 4, None, None, 5])), h.case(t([1, 2, 3, None, 4, 5])),
             h.case(t([-100, 100, -100, 0, 0, 0, 0]))]
    for n in range(3, 13):
        tests.append(h.case(h.random_tree(rng, n, -100, 100)))
    for _ in range(16):
        tests.append(h.case(h.random_tree(rng, rng.randint(2, 12), -100, 100)))
    for shape in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(h.random_tree(rng, rng.randint(10, 40), -100, 100, shape=shape)))
    for _ in range(6):                      # medium random trees whose answer fits
        while True:
            lv = h.random_tree(rng, rng.randint(30, 300), -100, 100)
            if _width(lv) <= LIMIT:
                break
        tests.append(h.case(lv))
    for _ in range(4):
        tests.append(h.case(t(_lvl(_caterpillar(rng, rng.randint(20, 300), 0.3, 8, -100, 100)[0]))))
    # two arms reaching the far ends of one level: the answer is close to 2^31 - 1
    for depth, lp, rp in ((31, 1, 2 ** 31 - 1), (31, 0, 2 ** 31 - 2), (30, 0, 2 ** 30 - 1), (31, 2 ** 30 - 1, 2 ** 31 - 1),
                          (16, 0, 2 ** 16 - 1), (25, 12345, 2 ** 25 - 7)):
        bits = lambda p: [1 + ((p >> (depth - 1 - i)) & 1) for i in range(1, depth)]   # steps below the first child
        root, _ = _arms(rng, bits(lp), bits(rp), -100, 100)
        tests.append(h.case(t(_lvl(root))))
    tests.append(h.case(t(_lvl(_arms(rng, [1] * 20, [2] * 20, -100, 100)[0]))))
    # largest: a deep path with hanging subtrees (64-bit positions overflow without renormalising), a complete tree,
    # the two-arm tree with a long tail under its leftmost end, a zigzag path
    tests.append(h.stress(h.case(t(_lvl(_caterpillar(rng, 1500, 0.25, 6, -100, 100)[0])))))
    tests.append(h.stress(h.case(h.random_tree(rng, 3000, -100, 100, shape="complete"))))
    root, ends = _arms(rng, [1] * 29 + [2], [2] * 30, -100, 100)
    tail, _ = _caterpillar(rng, 3000 - _count(root), 0.0, 1, -100, 100)
    ends[0][1] = tail
    tests.append(h.stress(h.case(t(_lvl(root)))))
    tests.append(h.stress(h.case(h.random_tree(rng, 3000, -100, 100, shape="zigzag"))))
    for s in tests:
        lv = s.split("\n")[0].split()
        assert len(lv) == 0 or _width([None if x == "null" else int(x) for x in lv]) <= LIMIT
        assert len([x for x in lv if x != "null"]) <= 3000
    return tests
