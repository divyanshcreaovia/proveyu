def solve(inorder, postorder):
    if not postorder:
        return None
    root = TreeNode(postorder[-1])
    m = inorder.index(postorder[-1])
    root.left = solve(inorder[:m], postorder[:m])
    root.right = solve(inorder[m + 1:], postorder[m:-1])
    return root
