def solve(n, edges):
    # Kosaraju, iterative
    adj = [[] for _ in range(n)]
    radj = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)
        radj[v].append(u)
    seen = [False] * n
    order = []
    for s in range(n):
        if seen[s]:
            continue
        seen[s] = True
        stack = [(s, 0)]
        while stack:
            u, i = stack[-1]
            if i < len(adj[u]):
                stack[-1] = (u, i + 1)
                v = adj[u][i]
                if not seen[v]:
                    seen[v] = True
                    stack.append((v, 0))
            else:
                stack.pop()
                order.append(u)
    comp = [False] * n
    count = 0
    for s in reversed(order):
        if comp[s]:
            continue
        count += 1
        comp[s] = True
        stack = [s]
        while stack:
            u = stack.pop()
            for v in radj[u]:
                if not comp[v]:
                    comp[v] = True
                    stack.append(v)
    return count
