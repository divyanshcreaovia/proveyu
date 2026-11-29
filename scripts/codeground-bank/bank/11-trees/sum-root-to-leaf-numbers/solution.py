def solve(root):
    total = 0
    stack = [(root, 0)]
    while stack:
        node, cur = stack.pop()
        if node is None:
            continue
        cur = cur * 10 + node.val
        if node.left is None and node.right is None:
            total += cur
        else:
            stack.append((node.left, cur))
            stack.append((node.right, cur))
    return total
