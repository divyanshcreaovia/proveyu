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


def rand_tree(rng, h, n, kind, lo=-100, hi=100):
    L, R = shape(rng, n, kind)
    return h.tree(level([rng.randint(lo, hi) for _ in range(n)], L, R))


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([1, 2, 5, 3, 4, None, 6])), h.case(t([0])), h.case(t([-100, 100])), h.case(t([1, None, 2])),
             h.case(t([1, 2, 3])), h.case(t([5, 5, 5, 5, 5, 5, 5])), h.case(t([1, 2, None, 3, None, 4])),
             h.case(t([1, None, 2, 3, None, 4])), h.case(t([-1, -2, -3, None, -4, -5]))]
    for kind in ("left", "right", "zigzag", "complete"):
        tests.append(h.case(rand_tree(rng, h, rng.randint(3, 9), kind)))
    for _ in range(30):
        tests.append(h.case(rand_tree(rng, h, rng.randint(2, 10), "random")))
    for kind in ("left", "zigzag", "complete"):
        tests.append(h.case(rand_tree(rng, h, rng.randint(50, 300), kind)))
    for _ in range(8):
        tests.append(h.case(rand_tree(rng, h, rng.randint(20, 600), "random")))
    for kind in ("left", "random", "zigzag", "complete"):
        tests.append(h.stress(h.case(rand_tree(rng, h, 2000, kind))))
    return tests
