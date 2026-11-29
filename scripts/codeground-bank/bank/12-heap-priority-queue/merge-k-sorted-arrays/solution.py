import heapq


def solve(lists):
    heap = [(row[0], r, 0) for r, row in enumerate(lists)]
    heapq.heapify(heap)
    out = []
    while heap:
        v, r, i = heap[0]
        out.append(v)
        if i + 1 < len(lists[r]):
            heapq.heapreplace(heap, (lists[r][i + 1], r, i + 1))
        else:
            heapq.heappop(heap)
    return out
