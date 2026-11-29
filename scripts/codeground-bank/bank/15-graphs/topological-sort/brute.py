def solve(n, edges):
    # each step, take the smallest unused node whose predecessors are all used
    preds = [[] for _ in range(n)]
    for u, v in edges:
        preds[v].append(u)
    used = [False] * n
    order = []
    for _ in range(n):
        for x in range(n):
            if not used[x] and all(used[p] for p in preds[x]):
                used[x] = True
                order.append(x)
                break
    return order
