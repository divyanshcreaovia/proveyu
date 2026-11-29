def solve(root):
    by_depth = {}

    def walk(n, d):
        if n:
            by_depth.setdefault(d, []).append(n.val)   # preorder: left before right in every level
            walk(n.left, d + 1)
            walk(n.right, d + 1)

    walk(root, 0)
    return [by_depth[d] if d % 2 == 0 else list(reversed(by_depth[d])) for d in range(len(by_depth))]
