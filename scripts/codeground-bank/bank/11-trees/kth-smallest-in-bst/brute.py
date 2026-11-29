def solve(root, k):
    values = []

    def walk(node):
        if node:
            values.append(node.val)
            walk(node.left)
            walk(node.right)

    walk(root)
    return sorted(values)[k - 1]
