def solve(root):
    def paths(node):
        if node.left is None and node.right is None:
            return [str(node.val)]
        out = []
        for child in (node.left, node.right):
            if child is not None:
                out += [str(node.val) + p for p in paths(child)]
        return out

    return sum(int(p) for p in paths(root))
