def solve(root, target, k):
    path = {}                               # value -> list of values from the root down to it

    def walk(n, p):
        if n:
            path[n.val] = p + [n.val]
            walk(n.left, path[n.val])
            walk(n.right, path[n.val])

    walk(root, [])
    pt = path[target]
    out = []
    for v, p in path.items():
        common = 0
        while common < min(len(p), len(pt)) and p[common] == pt[common]:
            common += 1
        if len(p) + len(pt) - 2 * common == k:
            out.append(v)
    return sorted(out)
