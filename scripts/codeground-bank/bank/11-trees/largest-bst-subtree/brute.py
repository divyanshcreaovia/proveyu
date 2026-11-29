def solve(root):
    def values(node):
        return [] if node is None else values(node.left) + [node.val] + values(node.right)

    def is_bst(node):
        v = values(node)
        return all(v[i] < v[i + 1] for i in range(len(v) - 1))

    best, queue = 0, [root]
    for node in queue:
        if is_bst(node):
            best = max(best, len(values(node)))
        queue += [c for c in (node.left, node.right) if c]
    return best
