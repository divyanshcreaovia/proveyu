import heapq


def solve(n, flights, src, dst, k):
    # Dijkstra over states (city, flights used so far)
    out = [[] for _ in range(n)]
    for u, v, w in flights:
        out[u].append((v, w))
    heap = [(0, src, 0)]
    seen = set()
    while heap:
        cost, u, used = heapq.heappop(heap)
        if u == dst:
            return cost
        if (u, used) in seen:
            continue
        seen.add((u, used))
        if used < k + 1:
            for v, w in out[u]:
                heapq.heappush(heap, (cost + w, v, used + 1))
    return -1
