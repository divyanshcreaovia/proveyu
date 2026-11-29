def solve(root):
    cells = []

    def walk(node, row, col):
        if node:
            cells.append((row, col, node.val))
            walk(node.left, row + 1, col - 1)
            walk(node.right, row + 1, col + 1)

    walk(root, 0, 0)
    if not cells:
        return []
    out = []
    for col in range(min(c for _, c, _ in cells), max(c for _, c, _ in cells) + 1):
        here = [(r, v) for r, c, v in cells if c == col]
        out.append([v for _, v in sorted(here)])
    return out
