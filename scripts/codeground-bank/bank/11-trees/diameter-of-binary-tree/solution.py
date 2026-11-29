def solve(root):
    height = {None: 0}
    best = 0
    stack = [(root, False)] if root else []
    while stack:
        node, done = stack.pop()
        if done:
            a, b = height[node.left], height[node.right]
            best = max(best, a + b)
            height[node] = 1 + max(a, b)
        else:
            stack.append((node, True))
            if node.left:
                stack.append((node.left, False))
            if node.right:
                stack.append((node.right, False))
    return best
