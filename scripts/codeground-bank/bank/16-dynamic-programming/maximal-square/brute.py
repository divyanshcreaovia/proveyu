def solve(matrix):
    r, c = len(matrix), len(matrix[0])
    best = 0
    for i in range(r):
        for j in range(c):
            k = best + 1  # only look for squares larger than the best so far
            while i + k <= r and j + k <= c and all(matrix[a][b] == 1 for a in range(i, i + k) for b in range(j, j + k)):
                best = k
                k += 1
    return best * best
