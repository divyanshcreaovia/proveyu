def solve(root):
    # post-order without recursion; height[node] = -1 marks an unbalanced subtree
    height = {None: 0}
    stack = [(root, False)] if root else []
    while stack:
        node, done = stack.pop()
        if done:
            a, b = height[node.left], height[node.right]
            if a < 0 or b < 0 or abs(a - b) > 1:
                return False
            height[node] = 1 + max(a, b)
        else:
            stack.append((node, True))
            if node.left:
                stack.append((node.left, False))
            if node.right:
                stack.append((node.right, False))
    return True
