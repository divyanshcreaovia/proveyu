def solve(n, edges):
    adj = [[] for _ in range(n)]
    for i, (u, v) in enumerate(edges):
        adj[u].append((v, i))
        adj[v].append((u, i))
    tin = [0] * n
    low = [0] * n
    timer = 0
    bridges = 0
    for s in range(n):
        if tin[s]:
            continue
        timer += 1
        tin[s] = low[s] = timer
        stack = [(s, -1, 0)]
        while stack:
            u, pe, i = stack[-1]
            if i < len(adj[u]):
                stack[-1] = (u, pe, i + 1)
                v, e = adj[u][i]
                if e == pe:
                    continue
                if tin[v]:
                    if tin[v] < low[u]:
                        low[u] = tin[v]
                else:
                    timer += 1
                    tin[v] = low[v] = timer
                    stack.append((v, e, 0))
            else:
                stack.pop()
                if stack:
                    p = stack[-1][0]
                    if low[u] < low[p]:
                        low[p] = low[u]
                    if low[u] > tin[p]:
                        bridges += 1
    return bridges
