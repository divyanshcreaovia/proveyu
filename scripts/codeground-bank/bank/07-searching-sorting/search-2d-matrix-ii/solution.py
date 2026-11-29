def solve(matrix, target):
    r, c = len(matrix), len(matrix[0])
    i, j = 0, c - 1
    while i < r and j >= 0:
        v = matrix[i][j]
        if v == target:
            return True
        if v > target:
            j -= 1
        else:
            i += 1
    return False
