def solve(root):
    # an undirected graph of the nodes; try every start node and walk to every other node
    adj, nodes, queue = {}, [], [root]
    for node in queue:
        nodes.append(node)
        adj.setdefault(node, [])
        for c in (node.left, node.right):
            if c:
                adj[node].append(c)
                adj.setdefault(c, []).append(node)
                queue.append(c)
    best = None
    for start in nodes:
        stack = [(start, None, start.val)]
        while stack:
            x, came, s = stack.pop()
            best = s if best is None else max(best, s)
            for y in adj[x]:
                if y is not came:
                    stack.append((y, x, s + y.val))
    return best
