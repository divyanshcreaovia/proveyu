def solve(root):
    # exact positions (Python integers do not overflow), all nodes of every depth
    pos = {}

    def walk(n, d, p):
        if n:
            pos.setdefault(d, []).append(p)
            walk(n.left, d + 1, 2 * p)
            walk(n.right, d + 1, 2 * p + 1)

    walk(root, 0, 0)
    return max([max(v) - min(v) + 1 for v in pos.values()] or [0])
