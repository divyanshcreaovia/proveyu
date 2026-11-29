def solve(preorder, inorder):
    if not preorder:
        return None
    root = TreeNode(preorder[0])
    m = inorder.index(preorder[0])
    root.left = solve(preorder[1:m + 1], inorder[:m])
    root.right = solve(preorder[m + 1:], inorder[m + 1:])
    return root
