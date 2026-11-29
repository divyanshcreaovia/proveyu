def _heights(root):
    """Height of every node (post-order, no recursion)."""
    height = {None: 0}
    order, stack = [], [root]
    while stack:
        node = stack.pop()
        order.append(node)
        if node.left:
            stack.append(node.left)
        if node.right:
            stack.append(node.right)
    for node in reversed(order):
        height[node] = 1 + max(height[node.left], height[node.right])
    return height, order


def _same(a, b):
    stack = [(a, b)]
    while stack:
        x, y = stack.pop()
        if x is None and y is None:
            continue
        if x is None or y is None or x.val != y.val:
            return False
        stack.append((x.left, y.left))
        stack.append((x.right, y.right))
    return True


def solve(root, subRoot):
    # only nodes with the same height as subRoot can match; those subtrees are disjoint, so this is O(n + m)
    hs = _heights(subRoot)[0][subRoot]
    height, order = _heights(root)
    return any(height[node] == hs and _same(node, subRoot) for node in order)
