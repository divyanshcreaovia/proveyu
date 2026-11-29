def solve(n, edges):
    # a cycle exists exactly when some node can reach itself
    adj = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)
    for s in range(n):
        seen, stack = set(), list(adj[s])
        while stack:
            x = stack.pop()
            if x == s:
                return True
            if x not in seen:
                seen.add(x)
                stack.extend(adj[x])
    return False
