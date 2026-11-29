def solve(matrix):
    zeros = [(i, j) for i, row in enumerate(matrix) for j, v in enumerate(row) if v == 0]
    out = [row[:] for row in matrix]
    for i, j in zeros:
        for k in range(len(out[0])):
            out[i][k] = 0
        for k in range(len(out)):
            out[k][j] = 0
    return out
