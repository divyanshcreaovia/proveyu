def solve(matrix, target):
    return any(target in row for row in matrix)
