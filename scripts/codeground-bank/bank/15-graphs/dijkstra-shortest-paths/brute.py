def solve(n, edges, src):
    dist = [None] * n
    dist[src] = 0
    for _ in range(n):
        for u, v, w in edges:
            if dist[u] is not None and (dist[v] is None or dist[u] + w < dist[v]):
                dist[v] = dist[u] + w
    return [-1 if d is None else d for d in dist]
