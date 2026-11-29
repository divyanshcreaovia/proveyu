def solve(root):
    order = []                              # BFS order with columns
    q = [(root, 0)] if root else []
    i = 0
    while i < len(q):
        n, c = q[i]
        i += 1
        order.append((c, n.val))
        if n.left:
            q.append((n.left, c - 1))
        if n.right:
            q.append((n.right, c + 1))
    cols = sorted(set(c for c, _ in order))
    return [next(v for c2, v in order if c2 == c) for c in cols]
