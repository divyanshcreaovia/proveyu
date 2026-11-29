def solve(root, p, q):
    parent = {root.val: None}
    nodes = {root.val: root}
    stack = [root]
    while stack:
        n = stack.pop()
        for c in (n.left, n.right):
            if c:
                parent[c.val] = n.val
                stack.append(c)
    ancestors = set()
    x = p
    while x is not None:
        ancestors.add(x)
        x = parent[x]
    x = q
    while x not in ancestors:
        x = parent[x]
    return x
