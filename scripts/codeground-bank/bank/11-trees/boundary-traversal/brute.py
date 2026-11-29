def solve(root):
    def kids(n):
        return [c for c in (n.left, n.right) if c]

    if not kids(root):
        return [root.val]
    # the left boundary: the path from root.left, preferring the left child
    left, n = [], root.left
    while n:
        left.append(n)
        n = n.left or n.right
    right, n = [], root.right
    while n:
        right.append(n)
        n = n.right or n.left
    order = []                              # all nodes in preorder (left subtree first)

    def pre(n):
        if n:
            order.append(n)
            pre(n.left)
            pre(n.right)

    pre(root)
    leaves = [n for n in order if not kids(n)]
    seq = [root] + [n for n in left if kids(n)] + leaves + [n for n in reversed(right) if kids(n)]
    seen, out = set(), []
    for n in seq:
        if id(n) not in seen:
            seen.add(id(n))
            out.append(n.val)
    assert len(out) == len(seq)
    return out
