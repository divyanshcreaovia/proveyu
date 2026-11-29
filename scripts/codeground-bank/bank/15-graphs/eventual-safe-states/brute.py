def solve(n, edges):
    adj = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)

    def reach(s):  # nodes reachable from s with at least one edge
        seen, stack = set(), list(adj[s])
        while stack:
            x = stack.pop()
            if x not in seen:
                seen.add(x)
                stack.extend(adj[x])
        return seen

    r = [reach(i) for i in range(n)]
    on_cycle = [i in r[i] for i in range(n)]
    return [u for u in range(n) if not on_cycle[u] and not any(on_cycle[v] for v in r[u])]
