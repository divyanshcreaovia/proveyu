def solve(root, k):
    vals = []

    def inorder(n):
        if n:
            inorder(n.left)
            vals.append(n.val)
            inorder(n.right)

    inorder(root)
    assert all(vals[i] < vals[i + 1] for i in range(len(vals) - 1)), "not a BST with different values"
    return any(vals[i] + vals[j] == k for i in range(len(vals)) for j in range(i + 1, len(vals)))
