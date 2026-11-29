def solve(edges):
    n = len(edges)
    for k in range(n - 1, -1, -1):
        adj = {i: [] for i in range(1, n + 1)}
        for i, (u, v) in enumerate(edges):
            if i != k:
                adj[u].append(v)
                adj[v].append(u)
        seen, stack = {1}, [1]
        while stack:
            for w in adj[stack.pop()]:
                if w not in seen:
                    seen.add(w)
                    stack.append(w)
        if len(seen) == n:
            return edges[k]
