def solve(root):
    order = []

    def pre(node):
        if node:
            order.append(node.val)
            pre(node.left)
            pre(node.right)

    pre(root)
    head = None
    for v in reversed(order):
        head = TreeNode(v, None, head)
    return head
