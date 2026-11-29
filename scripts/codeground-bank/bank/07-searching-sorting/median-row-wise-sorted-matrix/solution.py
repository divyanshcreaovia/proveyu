from bisect import bisect_right


def solve(matrix):
    total = len(matrix) * len(matrix[0])
    need = total // 2 + 1  # the median is the smallest v with at least need values <= v
    lo, hi = min(r[0] for r in matrix), max(r[-1] for r in matrix)
    while lo < hi:
        mid = (lo + hi) // 2
        if sum(bisect_right(r, mid) for r in matrix) >= need:
            hi = mid
        else:
            lo = mid + 1
    return lo
