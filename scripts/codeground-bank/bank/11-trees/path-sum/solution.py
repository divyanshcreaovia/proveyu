def solve(root, target):
    stack = [(root, target)] if root else []
    while stack:
        node, need = stack.pop()
        need -= node.val
        if node.left is None and node.right is None:
            if need == 0:
                return True
            continue
        if node.left:
            stack.append((node.left, need))
        if node.right:
            stack.append((node.right, need))
    return False
