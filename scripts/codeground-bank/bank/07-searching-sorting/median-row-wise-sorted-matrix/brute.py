def solve(matrix):
    vals = sorted(v for row in matrix for v in row)
    return vals[len(vals) // 2]
