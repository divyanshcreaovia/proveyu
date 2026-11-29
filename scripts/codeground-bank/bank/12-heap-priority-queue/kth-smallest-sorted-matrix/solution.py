def solve(matrix, k):
    rows, cols = len(matrix), len(matrix[0])

    def count_le(x):  # walk the staircase from the bottom-left corner
        i, j, cnt = rows - 1, 0, 0
        while i >= 0 and j < cols:
            if matrix[i][j] <= x:
                cnt += i + 1
                j += 1
            else:
                i -= 1
        return cnt

    lo, hi = matrix[0][0], matrix[-1][-1]
    while lo < hi:
        mid = (lo + hi) // 2
        if count_le(mid) >= k:
            hi = mid
        else:
            lo = mid + 1
    return lo
