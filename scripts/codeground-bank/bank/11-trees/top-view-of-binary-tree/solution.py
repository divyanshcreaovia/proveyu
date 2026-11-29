def solve(root):
    if root is None:
        return []
    first = {}
    level = [(root, 0)]
    while level:
        nxt = []
        for node, col in level:
            if col not in first:
                first[col] = node.val
            if node.left:
                nxt.append((node.left, col - 1))
            if node.right:
                nxt.append((node.right, col + 1))
        level = nxt
    return [first[c] for c in range(min(first), max(first) + 1)]
