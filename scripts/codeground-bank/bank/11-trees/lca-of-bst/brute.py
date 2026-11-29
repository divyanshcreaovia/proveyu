def solve(root, p, q):
    def path(node, target):
        if node is None:
            return None
        if node.val == target:
            return [node.val]
        for child in (node.left, node.right):
            rest = path(child, target)
            if rest is not None:
                return [node.val] + rest
        return None

    a, b = path(root, p), path(root, q)
    answer = None
    for x, y in zip(a, b):
        if x != y:
            break
        answer = x
    return answer
