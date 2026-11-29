def solve(matrix):
    n = len(matrix)
    prev = list(matrix[0])
    for i in range(1, n):
        row = matrix[i]
        cur = [0] * n
        for j in range(n):
            best = prev[j]
            if j > 0 and prev[j - 1] < best:
                best = prev[j - 1]
            if j + 1 < n and prev[j + 1] < best:
                best = prev[j + 1]
            cur[j] = row[j] + best
        prev = cur
    return min(prev)
