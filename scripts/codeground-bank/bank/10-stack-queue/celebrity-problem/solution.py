def solve(mat):
    n = len(mat)
    c = 0
    for i in range(1, n):
        if mat[c][i]:  # c knows i: c is not the celebrity, i may be
            c = i
    for i in range(n):
        if i != c and (mat[c][i] or not mat[i][c]):
            return -1
    return c
