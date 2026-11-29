import heapq


def solve(ops):
    heap, out = [], []
    for op in ops:
        if op[0] == 1:
            heapq.heappush(heap, op[1])
        elif op[0] == 2:
            out.append(heapq.heappop(heap))
        else:
            out.append(heap[0])
    return out
