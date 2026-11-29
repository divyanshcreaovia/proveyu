def solve(n, edges):
    # an edge lies on a cycle exactly when its ends stay connected without it
    for i, (a, b) in enumerate(edges):
        adj = [[] for _ in range(n)]
        for j, (u, v) in enumerate(edges):
            if j != i:
                adj[u].append(v)
                adj[v].append(u)
        seen, stack = {a}, [a]
        while stack:
            x = stack.pop()
            for y in adj[x]:
                if y not in seen:
                    seen.add(y)
                    stack.append(y)
        if b in seen:
            return True
    return False
