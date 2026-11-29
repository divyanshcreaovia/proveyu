def solve(mat):
    zeros = [(i, j) for i, row in enumerate(mat) for j, v in enumerate(row) if v == 0]
    return [[min(abs(i - a) + abs(j - b) for a, b in zeros) for j in range(len(row))] for i, row in enumerate(mat)]
