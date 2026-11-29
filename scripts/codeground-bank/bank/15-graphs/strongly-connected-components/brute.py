def solve(n, edges):
    adj = [[] for _ in range(n)]
    for u, v in edges:
        adj[u].append(v)
    reach = []
    for s in range(n):
        seen, stack = {s}, [s]
        while stack:
            for v in adj[stack.pop()]:
                if v not in seen:
                    seen.add(v)
                    stack.append(v)
        reach.append(seen)
    # two nodes are in the same component when each reaches the other; count the smallest node of each component
    return sum(1 for i in range(n) if all(not (j in reach[i] and i in reach[j]) for j in range(i)))
