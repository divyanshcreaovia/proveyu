def solve(n, flights, src, dst, k):
    INF = float('inf')
    dist = [INF] * n
    dist[src] = 0
    for _ in range(k + 1):
        nd = dist[:]
        changed = False
        for u, v, w in flights:
            du = dist[u]
            if du + w < nd[v]:
                nd[v] = du + w
                changed = True
        dist = nd
        if not changed:
            break
    return -1 if dist[dst] == INF else dist[dst]
