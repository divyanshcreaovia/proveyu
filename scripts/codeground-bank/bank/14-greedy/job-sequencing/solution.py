import heapq


def solve(jobs):
    heap = []
    for d, p in sorted(jobs):
        heapq.heappush(heap, p)
        if len(heap) > d:
            heapq.heappop(heap)  # too many jobs due by d: drop the cheapest
    return [len(heap), sum(heap)]
