import heapq


def solve(heights):
    r, c = len(heights), len(heights[0])
    flat = [v for row in heights for v in row]
    n = r * c
    best = [float('inf')] * n
    best[0] = 0
    heap = [(0, 0)]
    while heap:
        e, u = heapq.heappop(heap)
        if u == n - 1:
            return e
        if e > best[u]:
            continue
        i, j = divmod(u, c)
        hu = flat[u]
        for v, ok in ((u - c, i > 0), (u + c, i < r - 1), (u - 1, j > 0), (u + 1, j < c - 1)):
            if ok:
                ne = abs(flat[v] - hu)
                if ne < e:
                    ne = e
                if ne < best[v]:
                    best[v] = ne
                    heapq.heappush(heap, (ne, v))
    return best[n - 1]
