def solve(dims):
    m = len(dims) - 1  # number of matrices
    cost = [[0] * m for _ in range(m)]
    for length in range(2, m + 1):
        for i in range(m - length + 1):
            j = i + length - 1
            di, dj = dims[i], dims[j + 1]
            ci = cost[i]
            best = min(ci[k] + cost[k + 1][j] + di * dims[k + 1] * dj for k in range(i, j))
            ci[j] = best
    return cost[0][m - 1] if m > 0 else 0
