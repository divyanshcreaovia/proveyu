def solve(root, val):
    # rebuild the tree by inserting the old values in level order, then val
    order, queue = [], [root] if root else []
    for node in queue:
        order.append(node.val)
        queue += [c for c in (node.left, node.right) if c]
    new_root = None
    for v in order + [val]:
        new = TreeNode(v)
        if new_root is None:
            new_root = new
            continue
        cur = new_root
        while True:
            side = "left" if v < cur.val else "right"
            if getattr(cur, side) is None:
                setattr(cur, side, new)
                break
            cur = getattr(cur, side)
    return new_root
