def solve(root):
    count = 0

    def walk(node, path):
        nonlocal count
        if node is None:
            return
        path.append(node.val)
        if all(v <= node.val for v in path):
            count += 1
        walk(node.left, path)
        walk(node.right, path)
        path.pop()

    walk(root, [])
    return count
