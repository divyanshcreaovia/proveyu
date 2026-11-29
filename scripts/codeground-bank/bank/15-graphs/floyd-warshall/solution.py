def solve(n, edges):
    INF = 10 ** 9
    d = [[INF] * n for _ in range(n)]
    for i in range(n):
        d[i][i] = 0
    for u, v, w in edges:
        if w < d[u][v]:
            d[u][v] = w
    for k in range(n):
        dk = d[k]
        for i in range(n):
            di = d[i]
            dik = di[k]
            if dik == INF:
                continue
            d[i] = [a if a <= dik + b else dik + b for a, b in zip(di, dk)]
    return [[-1 if x == INF else x for x in row] for row in d]
