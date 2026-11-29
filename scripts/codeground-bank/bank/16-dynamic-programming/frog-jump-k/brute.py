import heapq


def solve(heights, k):
    # Dijkstra: stones are nodes, a jump i -> j (i < j <= i + k) is an edge of weight |h[i] - h[j]|
    n = len(heights)
    dist = [None] * n
    pq = [(0, 0)]
    while pq:
        d, i = heapq.heappop(pq)
        if dist[i] is not None:
            continue
        dist[i] = d
        for j in range(i + 1, min(n, i + k + 1)):
            if dist[j] is None:
                heapq.heappush(pq, (d + abs(heights[i] - heights[j]), j))
    return dist[n - 1]
