def solve(n, edges):
    # Prim on an adjacency matrix, O(n^2)
    INF = float('inf')
    w = [[INF] * n for _ in range(n)]
    for u, v, c in edges:
        w[u][v] = min(w[u][v], c)
        w[v][u] = min(w[v][u], c)
    best = [INF] * n
    best[0] = 0
    done = [False] * n
    total = 0
    for _ in range(n):
        u = min((i for i in range(n) if not done[i]), key=lambda i: best[i])
        done[u] = True
        total += best[u]
        for v in range(n):
            if not done[v] and w[u][v] < best[v]:
                best[v] = w[u][v]
    return total
