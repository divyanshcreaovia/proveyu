def shape(rng, n, kind="random", path=4000):
    """Children of a binary tree with n nodes (root 0): L[i], R[i] are indexes or None.
    kind: random, complete, left, right, zigzag, caterpillar (a path of `path` nodes with a random part under its end)."""
    L, R = [None] * n, [None] * n
    if kind == "complete":
        for i in range(n):
            if 2 * i + 1 < n:
                L[i] = 2 * i + 1
            if 2 * i + 2 < n:
                R[i] = 2 * i + 2
        return L, R
    if kind in ("left", "right", "zigzag"):
        for i in range(n - 1):
            if kind == "left" or (kind == "zigzag" and i % 2 == 0):
                L[i] = i + 1
            else:
                R[i] = i + 1
        return L, R
    start = 1
    free = [(0, 0), (0, 1)]
    if kind == "caterpillar":
        p = min(path, n)
        for i in range(p - 1):
            if rng.random() < 0.5:
                L[i] = i + 1
            else:
                R[i] = i + 1
        start, free = p, [(p - 1, 0), (p - 1, 1)]
    for i in range(start, n):
        k = rng.randrange(len(free))
        par, side = free[k]
        free[k] = free[-1]
        free.pop()
        (L if side == 0 else R)[par] = i
        free.append((i, 0))
        free.append((i, 1))
    return L, R


def level(vals, L, R):
    """Level order (None for a missing child) of the tree with root 0."""
    if not vals:
        return []
    out, q, i = [], [0], 0
    while i < len(q):
        x = q[i]
        i += 1
        if x is None:
            out.append(None)
            continue
        out.append(vals[x])
        q.append(L[x])
        q.append(R[x])
    while out and out[-1] is None:
        out.pop()
    return out


def inorder(L, R):
    out, st, x = [], [], 0 if L else None
    while st or x is not None:
        while x is not None:
            st.append(x)
            x = L[x]
        x = st.pop()
        out.append(x)
        x = R[x]
    return out


def preorder(L, R):
    out, st = [], [0] if L else []
    while st:
        x = st.pop()
        out.append(x)
        if R[x] is not None:
            st.append(R[x])
        if L[x] is not None:
            st.append(L[x])
    return out


def postorder(L, R):
    out, st = [], [0] if L else []
    while st:  # reverse of (root, right, left) preorder
        x = st.pop()
        out.append(x)
        if L[x] is not None:
            st.append(L[x])
        if R[x] is not None:
            st.append(R[x])
    return out[::-1]


def bst_vals(L, R, sorted_values):
    """Values that make the shape a BST: the k-th node in inorder gets the k-th value."""
    vals = [0] * len(L)
    for k, x in enumerate(inorder(L, R)):
        vals[x] = sorted_values[k]
    return vals


def depth(L, R):
    if not L:
        return 0
    best, st = 0, [(0, 1)]
    while st:
        x, d = st.pop()
        best = max(best, d)
        for c in (L[x], R[x]):
            if c is not None:
                st.append((c, d + 1))
    return best


LO, HI = -2 ** 31, 2 ** 31 - 1


def valid(rng, n, kind, lo=LO, hi=HI, ends=False):
    L, R = shape(rng, n, kind)
    vals = sorted(rng.sample(range(lo, hi + 1), n))
    if ends:
        vals[0], vals[-1] = LO, HI
    return L, R, bst_vals(L, R, vals)


def bounds(L, R, vals, target):
    """(parent, low, high): the open range the node must lie in, from its ancestors."""
    st = [(0, None, None, None)]
    while st:
        x, par, low, high = st.pop()
        if x == target:
            return par, low, high
        if L[x] is not None:
            st.append((L[x], x, low, vals[x]))
        if R[x] is not None:
            st.append((R[x], x, vals[x], high))


def break_it(rng, L, R, vals):
    n = len(vals)
    way = rng.randrange(3)
    if way == 0 or n < 3:  # swap two values
        a, b = rng.sample(range(n), 2)
        vals[a], vals[b] = vals[b], vals[a]
        return
    for _ in range(50):  # a value that passes the parent check but breaks an older ancestor's bound
        x = rng.randrange(1, n)
        par, low, high = bounds(L, R, vals, x)
        if L[par] == x and low is not None:
            vals[x] = low if way == 1 or low == LO else max(LO, low - rng.randint(0, 3))
            return
        if R[par] == x and high is not None:
            vals[x] = high if way == 1 or high == HI else min(HI, high + rng.randint(0, 3))
            return
    a, b = rng.sample(range(n), 2)
    vals[a], vals[b] = vals[b], vals[a]


def case(rng, h, n, kind, bad, **kw):
    L, R, vals = valid(rng, n, kind, **kw)
    if bad and n > 1:
        break_it(rng, L, R, vals)
    return h.case(h.tree(level(vals, L, R)))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([2, 1, 3])), h.case(t([5, 1, 4, None, None, 3, 6])), h.case(t([1, 1])), h.case(t([1, None, 1])),
             h.case(t([LO])), h.case(t([HI])), h.case(t([LO, None, HI])), h.case(t([HI, LO])), h.case(t([LO, LO])),
             h.case(t([HI, None, HI])), h.case(t([5, 4, 6, None, None, 3, 7])), h.case(t([10, 5, 15, None, None, 6, 20])),
             h.case(t([3, 1, 5, 0, 2, 4, 6])), h.case(t([LO, None, HI, LO])), h.case(t([0, LO, HI, None, -1, 1])),
             h.case(t([0, LO, HI, None, 0]))]
    for i in range(32):
        tests.append(case(rng, h, rng.randint(2, 10), "random", i % 2 == 1, lo=-20, hi=20))
    for i, kind in enumerate(("left", "right", "zigzag", "complete", "random", "random")):
        tests.append(case(rng, h, rng.randint(50, 600), kind, i % 2 == 0, ends=i == 4))
    for i in range(6):
        tests.append(case(rng, h, rng.randint(200, 2000), "random", i % 3 != 0))
    tests.append(h.stress(case(rng, h, 10 ** 4, "random", False, ends=True)))
    tests.append(h.stress(case(rng, h, 10 ** 4, "caterpillar", False)))
    tests.append(h.stress(case(rng, h, 10 ** 4, "complete", True)))
    return tests
