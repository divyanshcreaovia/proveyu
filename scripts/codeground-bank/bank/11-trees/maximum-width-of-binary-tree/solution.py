def solve(root):
    if root is None:
        return 0
    best, level = 0, [(root, 0)]
    while level:
        base = level[0][1]
        best = max(best, level[-1][1] - base + 1)
        nxt = []
        for node, pos in level:
            p = pos - base                  # renormalise so the numbers stay small
            if node.left:
                nxt.append((node.left, 2 * p))
            if node.right:
                nxt.append((node.right, 2 * p + 1))
        level = nxt
    return best
