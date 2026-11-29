def solve(n, edges):
    adj = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)
        adj[v].append(u)
    for a in adj:
        a.sort()
    seen = [False] * n
    seen[0] = True
    order = [0]
    stack = [(0, 0)]  # (node, index of the next neighbour to try)
    while stack:
        u, i = stack[-1]
        a = adj[u]
        while i < len(a) and seen[a[i]]:
            i += 1
        if i == len(a):
            stack.pop()
            continue
        stack[-1] = (u, i + 1)
        v = a[i]
        seen[v] = True
        order.append(v)
        stack.append((v, 0))
    return order
