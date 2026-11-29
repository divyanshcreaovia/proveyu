def solve(root):
    def left_height(n):
        h = 0
        while n:
            h += 1
            n = n.left
        return h

    total = 0
    node = root
    while node:
        hl, hr = left_height(node.left), left_height(node.right)
        if hl == hr:            # the left subtree is perfect with height hl
            total += 1 << hl
            node = node.right
        else:                   # the right subtree is perfect with height hr
            total += 1 << hr
            node = node.left
    return total
