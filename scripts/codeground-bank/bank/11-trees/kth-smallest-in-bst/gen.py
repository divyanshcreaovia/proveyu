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


def bst_case(rng, h, n, kind, k=None, lo=-V, hi=V):
    L, R = shape(rng, n, kind)
    vals = bst_vals(L, R, sorted(rng.sample(range(lo, hi + 1), n)))
    if k is None:
        k = rng.randint(1, n)
    return h.case(h.tree(level(vals, L, R)), k)


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([3, 1, 4, None, 2]), 1), h.case(t([5, 3, 6, 2, 4, None, None, 1]), 3), h.case(t([7]), 1),
             h.case(t([-V]), 1), h.case(t([V, -V]), 2), h.case(t([V, -V]), 1), h.case(t([-V, None, V]), 2),
             h.case(t([2, 1, 3]), 3), h.case(t([4, 2, 6, 1, 3, 5, 7]), 4), h.case(t([4, 2, 6, 1, 3, 5, 7]), 7)]
    for i in range(30):
        n = rng.randint(2, 10)
        k = [1, n, None][i % 3]
        tests.append(bst_case(rng, h, n, "random", k, -50, 50))
    for kind in ("left", "right", "zigzag", "complete"):
        tests.append(bst_case(rng, h, rng.randint(100, 800), kind))
    for _ in range(6):
        tests.append(bst_case(rng, h, rng.randint(100, 3000), "random"))
    n = 10 ** 4
    tests.append(h.stress(bst_case(rng, h, n, "random", n)))
    tests.append(h.stress(bst_case(rng, h, n, "caterpillar", n // 2)))
    tests.append(h.stress(bst_case(rng, h, n, "complete", n - 1)))
    return tests
