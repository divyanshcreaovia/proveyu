def solve(root):
    def values(node):
        return [] if node is None else values(node.left) + [node.val] + values(node.right)

    def ok(node):
        if node is None:
            return True
        if any(v >= node.val for v in values(node.left)) or any(v <= node.val for v in values(node.right)):
            return False
        return ok(node.left) and ok(node.right)

    return ok(root)
