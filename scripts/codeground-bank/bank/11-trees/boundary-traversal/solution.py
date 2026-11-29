def solve(root):
    def leaf(n):
        return n.left is None and n.right is None

    if leaf(root):
        return [root.val]
    res = [root.val]
    n = root.left
    while n and not leaf(n):
        res.append(n.val)
        n = n.left if n.left else n.right
    stack = [root]
    while stack:
        n = stack.pop()
        if leaf(n):
            res.append(n.val)
            continue
        if n.right:
            stack.append(n.right)
        if n.left:
            stack.append(n.left)
    right = []
    n = root.right
    while n and not leaf(n):
        right.append(n.val)
        n = n.right if n.right else n.left
    res.extend(reversed(right))
    return res
