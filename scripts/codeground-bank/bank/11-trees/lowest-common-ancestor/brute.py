def solve(root, p, q):
    def path(n, x):
        if n is None:
            return None
        if n.val == x:
            return [n.val]
        for c in (n.left, n.right):
            r = path(c, x)
            if r is not None:
                return [n.val] + r
        return None

    vals = []
    st = [root]
    while st:
        n = st.pop()
        if n:
            vals.append(n.val)
            st += [n.left, n.right]
    assert len(set(vals)) == len(vals)
    a, b = path(root, p), path(root, q)
    i = 0
    while i < min(len(a), len(b)) and a[i] == b[i]:
        i += 1
    return a[i - 1]
