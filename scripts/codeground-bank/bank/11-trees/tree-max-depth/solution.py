def solve(root):
    depth = 0
    level = [root] if root else []
    while level:
        depth += 1
        nxt = []
        for node in level:
            if node.left:
                nxt.append(node.left)
            if node.right:
                nxt.append(node.right)
        level = nxt
    return depth
