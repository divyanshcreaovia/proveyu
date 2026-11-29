import heapq


def solve(nums):
    low, high, out = [], [], []  # low: max-heap (negated) of the smaller half, high: min-heap of the larger half
    for x in nums:
        if low and x > -low[0]:
            heapq.heappush(high, x)
        else:
            heapq.heappush(low, -x)
        if len(low) > len(high) + 1:
            heapq.heappush(high, -heapq.heappop(low))
        elif len(high) > len(low):
            heapq.heappush(low, -heapq.heappop(high))
        out.append(-2 * low[0] if len(low) > len(high) else high[0] - low[0])
    return out
