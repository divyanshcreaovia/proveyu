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


V = 10 ** 5


def cat_complete(n, p):
    """A path of p nodes (alternating sides) with a complete tree of the other n - p nodes under its end."""
    L, R = [None] * n, [None] * n
    for i in range(p - 1):
        if i % 2 == 0:
            L[i] = i + 1
        else:
            R[i] = i + 1
    m = n - p + 1  # the complete part, its root is node p - 1
    for j in range(m):
        if 2 * j + 1 < m:
            L[p - 1 + j] = p - 1 + 2 * j + 1
        if 2 * j + 2 < m:
            R[p - 1 + j] = p - 1 + 2 * j + 2
    return L, R


def bstish(rng, L, R, lo, hi, breaks):
    """BST values for the shape, then `breaks` random changes (swaps or new values)."""
    n = len(L)
    if hi - lo + 1 >= n:
        vals = bst_vals(L, R, sorted(rng.sample(range(lo, hi + 1), n)))
    else:
        vals = bst_vals(L, R, sorted(rng.randint(lo, hi) for _ in range(n)))
    for _ in range(breaks):
        if rng.random() < 0.5:
            a, b = rng.randrange(n), rng.randrange(n)
            vals[a], vals[b] = vals[b], vals[a]
        else:
            vals[rng.randrange(n)] = rng.randint(lo, hi)
    return vals


def rand_case(rng, h, n, kind, lo, hi, breaks):
    L, R = shape(rng, n, kind)
    return h.case(h.tree(level(bstish(rng, L, R, lo, hi, breaks), L, R)))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([10, 5, 15, 1, 8, None, 7])), h.case(t([4, 2, 7, 2, 3, 5, None, 2, None, None, None, None, None, 1])),
             h.case(t([7])), h.case(t([-V])), h.case(t([2, 1, 3])), h.case(t([2, 2, 2])), h.case(t([1, 1])),
             h.case(t([V, -V, V])), h.case(t([5, 4, 6, None, None, 3, 7])), h.case(t([3, 2, 4, None, None, 1])),
             h.case(t([1, 2, 3, 4, 5, 6, 7])), h.case(t([0, None, -1]))]
    for i in range(32):
        n = rng.randint(2, 10)
        if i % 4 == 0:
            tests.append(rand_case(rng, h, n, "random", -5, 5, n))  # mostly random values
        else:
            tests.append(rand_case(rng, h, n, "random", -50, 50, i % 3))
    for i, kind in enumerate(("left", "right", "zigzag", "complete")):
        tests.append(rand_case(rng, h, rng.randint(100, 600), kind, -V, V, 1 + i))
    for i in range(6):
        tests.append(rand_case(rng, h, rng.randint(100, 2000), "random", -V, V, [0, 1, 3, 10, 30, 100][i]))
    n = 5 * 10 ** 4
    L, R = cat_complete(n, 4900)
    vals = bstish(rng, L, R, 0, V - 1, 0)
    x = n - 1  # the last node gets its parent's value: no subtree on the long path is a BST any more
    vals[x] = vals[next(i for i in range(n) if L[i] == x or R[i] == x)]
    tests.append(h.stress(h.case(h.tree(level(vals, L, R)))))
    L, R = cat_complete(n, 4900)
    tests.append(h.stress(h.case(h.tree(level(bstish(rng, L, R, 0, V - 1, 0), L, R)))))
    tests.append(h.stress(rand_case(rng, h, n, "complete", 0, V - 1, 5)))
    return tests
