def solve(matrix, target):
    r, c = len(matrix), len(matrix[0])
    lo, hi = 0, r * c - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        v = matrix[mid // c][mid % c]
        if v == target:
            return True
        if v < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return False
