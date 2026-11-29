def solve(n, edges):
    # Bellman-Ford from every node
    out = []
    for s in range(n):
        d = [None] * n
        d[s] = 0
        for _ in range(n):
            changed = False
            for u, v, w in edges:
                if d[u] is not None and (d[v] is None or d[u] + w < d[v]):
                    d[v] = d[u] + w
                    changed = True
            if not changed:
                break
        out.append([-1 if x is None else x for x in d])
    return out
