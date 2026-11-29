from collections import deque


def solve(n, edges):
    rev = [[] for _ in range(n)]
    outdeg = [0] * n
    for u, v in edges:
        rev[v].append(u)
        outdeg[u] += 1
    q = deque(i for i in range(n) if outdeg[i] == 0)
    safe = [False] * n
    while q:
        v = q.popleft()
        safe[v] = True
        for u in rev[v]:
            outdeg[u] -= 1
            if outdeg[u] == 0:
                q.append(u)
    return [i for i in range(n) if safe[i]]
