def solve(root):
    if root is None:
        return []
    last = {}
    level = [(root, 0)]
    while level:
        nxt = []
        for node, col in level:
            last[col] = node.val
            if node.left:
                nxt.append((node.left, col - 1))
            if node.right:
                nxt.append((node.right, col + 1))
        level = nxt
    return [last[c] for c in range(min(last), max(last) + 1)]
