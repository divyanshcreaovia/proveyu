def solve(root):
    by_depth = {}

    def walk(n, d):
        if n:
            by_depth.setdefault(d, []).append(n.val)
            walk(n.left, d + 1)
            walk(n.right, d + 1)

    walk(root, 0)
    return [by_depth[d][-1] for d in range(len(by_depth))]
