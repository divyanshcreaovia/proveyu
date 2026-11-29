def solve(inorder, postorder):
    if not inorder:
        return None
    pos = {v: i for i, v in enumerate(inorder)}
    # walk postorder backwards (root, right, left) with a stack instead of recursion
    k = len(postorder) - 1
    root = TreeNode(postorder[k])
    stack = [root]
    for k in range(len(postorder) - 2, -1, -1):
        node = TreeNode(postorder[k])
        parent = stack[-1]
        if pos[node.val] > pos[parent.val]:
            parent.right = node
        else:
            while stack and pos[stack[-1].val] > pos[node.val]:
                parent = stack.pop()
            parent.left = node
        stack.append(node)
    return root
