def solve(matrix, k):
    return sorted(x for row in matrix for x in row)[k - 1]
