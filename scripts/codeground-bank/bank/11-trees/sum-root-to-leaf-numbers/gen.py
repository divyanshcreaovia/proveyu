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


INT_MAX = 2 ** 31 - 1


def grow(rng, n, maxd=10):
    """A random tree of n nodes with at most maxd nodes on every root-to-leaf path."""
    L, R, D = [None] * n, [None] * n, [1] * n
    free = [(0, 0), (0, 1)]
    for i in range(1, n):
        k = rng.randrange(len(free))
        par, side = free[k]
        free[k] = free[-1]
        free.pop()
        (L if side == 0 else R)[par] = i
        D[i] = D[par] + 1
        if D[i] < maxd:
            free.append((i, 0))
            free.append((i, 1))
    return L, R, D


def total(vals, L, R):
    s, st = 0, [(0, 0)]
    while st:
        x, cur = st.pop()
        cur = cur * 10 + vals[x]
        if L[x] is None and R[x] is None:
            s += cur
        for c in (L[x], R[x]):
            if c is not None:
                st.append((c, cur))
    return s


def digits_tree(rng, h, n, maxd=10, low=0):
    L, R, D = grow(rng, n, maxd)
    vals = [rng.randint(low, 9) for _ in range(n)]
    d = 1
    while total(vals, L, R) > INT_MAX:  # zero the top levels until the answer fits in 32 bits
        for i in range(n):
            if D[i] == d:
                vals[i] = 0
        d += 1
    return h.tree(level(vals, L, R))


def path(digits, right=True):
    out = [digits[0]]
    for v in digits[1:]:
        out += [None, v] if right else [v, None]
    while out and out[-1] is None:
        out.pop()
    return out


def generate(rng, h):
    t = h.tree
    tests = [h.case(t([0])), h.case(t([9])), h.case(t([1, 2, 3])), h.case(t([4, 9, 0, 5, 1])),
             h.case(t(path([2, 1, 4, 7, 4, 8, 3, 6, 4, 7]))), h.case(t(path([1, 2, 3, 4, 5, 6, 7, 8, 9, 0], False))),
             h.case(t(path([0, 0, 0, 0, 0, 0, 0, 0, 0, 1]))), h.case(t(path([9, 9, 9, 9, 9, 9, 9, 9, 9], False))),
             h.case(t([1, 0, 0, 7, None, None, 7, 3, None, None, 3, 7, None, None, 7, 4, None, None, 4, 1, None, None, 1,
                       8, None, None, 8, 2, None, None, 2, 3, None, None, 3])),
             h.case(t([0, 0, 0, 0, 0, 0, 0])), h.case(t([1, None, 0, 0, 0]))]
    for _ in range(30):
        tests.append(h.case(digits_tree(rng, h, rng.randint(2, 10))))
    for _ in range(10):
        tests.append(h.case(digits_tree(rng, h, rng.randint(20, 300), low=rng.choice([0, 5]))))
    for _ in range(3):
        tests.append(h.stress(h.case(digits_tree(rng, h, 1000))))
    return tests
