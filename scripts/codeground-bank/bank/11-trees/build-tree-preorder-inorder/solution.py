def solve(preorder, inorder):
    pos = {v: i for i, v in enumerate(inorder)}
    nxt = [0]

    def build(lo, hi):
        if lo > hi:
            return None
        v = preorder[nxt[0]]
        nxt[0] += 1
        node = TreeNode(v)
        m = pos[v]
        node.left = build(lo, m - 1)
        node.right = build(m + 1, hi)
        return node

    return build(0, len(inorder) - 1)
