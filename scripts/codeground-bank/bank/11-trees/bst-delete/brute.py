def solve(root, key):
    def delete(node, key):
        if node is None:
            return None
        if key < node.val:
            node.left = delete(node.left, key)
            return node
        if key > node.val:
            node.right = delete(node.right, key)
            return node
        if node.left is None:
            return node.right
        if node.right is None:
            return node.left
        smallest = min(collect(node.right))
        node.val = smallest
        node.right = delete(node.right, smallest)
        return node

    def collect(node):
        return [] if node is None else collect(node.left) + [node.val] + collect(node.right)

    return delete(root, key)
