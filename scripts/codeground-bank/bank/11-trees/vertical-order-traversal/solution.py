def solve(root):
    if root is None:
        return []
    cells, queue = [], [(root, 0, 0)]
    for node, row, col in queue:
        cells.append((col, row, node.val))
        if node.left:
            queue.append((node.left, row + 1, col - 1))
        if node.right:
            queue.append((node.right, row + 1, col + 1))
    cells.sort()
    out = []
    for i, (col, row, val) in enumerate(cells):
        if i == 0 or col != cells[i - 1][0]:
            out.append([])
        out[-1].append(val)
    return out
