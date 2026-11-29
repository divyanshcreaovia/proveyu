def solve(root):
    best = root.val

    def down(node):  # the best path that starts at node and goes down (or 0 if nothing helps)
        nonlocal best
        if node is None:
            return 0
        left = max(down(node.left), 0)
        right = max(down(node.right), 0)
        best = max(best, node.val + left + right)
        return node.val + max(left, right)

    down(root)
    return best
