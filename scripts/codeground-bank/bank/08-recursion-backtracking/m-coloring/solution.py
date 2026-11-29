def solve(n, edges, m):
    # chromatic number by dynamic programming over subsets of nodes: is it at most m?
    adj = [0] * n
    for u, v in edges:
        adj[u] |= 1 << v
        adj[v] |= 1 << u
    full = (1 << n) - 1
    indep = [True] * (full + 1)
    for mask in range(1, full + 1):
        low = (mask & -mask).bit_length() - 1
        rest = mask & (mask - 1)
        indep[mask] = indep[rest] and not (adj[low] & rest)
    INF = n + 1
    best = [INF] * (full + 1)
    best[0] = 0
    for mask in range(1, full + 1):
        low = mask & -mask
        rest = mask ^ low
        sub = rest
        b = INF
        while True:                      # color class: the lowest node plus any subset of the rest
            s = sub | low
            if indep[s] and best[mask ^ s] + 1 < b:
                b = best[mask ^ s] + 1
            if sub == 0:
                break
            sub = (sub - 1) & rest
        best[mask] = b
    return best[full] <= m
