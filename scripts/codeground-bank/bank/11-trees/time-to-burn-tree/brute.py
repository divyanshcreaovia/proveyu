def solve(root, start):
    path = {}

    def walk(n, p):
        if n:
            path[n.val] = p + [n.val]
            walk(n.left, path[n.val])
            walk(n.right, path[n.val])

    walk(root, [])
    ps = path[start]
    best = 0
    for p in path.values():
        common = 0
        while common < min(len(p), len(ps)) and p[common] == ps[common]:
            common += 1
        best = max(best, len(p) + len(ps) - 2 * common)
    return best
