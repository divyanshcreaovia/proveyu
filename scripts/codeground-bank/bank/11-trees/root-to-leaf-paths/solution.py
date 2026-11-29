def solve(root):
    out = []
    stack = [(root, str(root.val))] if root else []
    while stack:
        node, path = stack.pop()
        if node.left is None and node.right is None:
            out.append(path)
            continue
        if node.right:
            stack.append((node.right, path + "->" + str(node.right.val)))
        if node.left:
            stack.append((node.left, path + "->" + str(node.left.val)))
    return out
