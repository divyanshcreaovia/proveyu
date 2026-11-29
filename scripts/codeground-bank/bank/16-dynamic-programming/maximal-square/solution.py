def solve(matrix):
    cols = len(matrix[0])
    side = [0] * (cols + 1)  # side[j + 1]: side of the largest all-1 square with bottom-right corner (i, j)
    best = 0
    for row in matrix:
        diag = 0  # side[j] of the previous row
        for j in range(cols):
            up = side[j + 1]
            if row[j]:
                m = up if up < side[j] else side[j]
                if diag < m:
                    m = diag
                side[j + 1] = m + 1
                if m + 1 > best:
                    best = m + 1
            else:
                side[j + 1] = 0
            diag = up
    return best * best
