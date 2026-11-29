def solve(root, key):
    parent, node = None, root
    while node and node.val != key:
        parent, node = node, (node.left if key < node.val else node.right)
    if node is None:
        return root
    if node.left and node.right:
        # copy the smallest value of the right subtree, then unlink that node
        sp, s = node, node.right
        while s.left:
            sp, s = s, s.left
        node.val = s.val
        if sp is node:
            sp.right = s.right
        else:
            sp.left = s.right
        return root
    child = node.left if node.left else node.right
    if parent is None:
        return child
    if parent.left is node:
        parent.left = child
    else:
        parent.right = child
    return root
