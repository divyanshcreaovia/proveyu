def solve(mat):
    n = len(mat)
    for c in range(n):
        if all(mat[c][j] == 0 for j in range(n)) and all(mat[i][c] == 1 for i in range(n) if i != c):
            return c
    return -1
