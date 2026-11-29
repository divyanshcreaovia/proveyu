def solve(triangle):
    # bottom-up: best[j] = smallest sum from cell j of the current row down to the bottom
    best = list(triangle[-1])
    for i in range(len(triangle) - 2, -1, -1):
        row = triangle[i]
        best = [row[j] + (best[j] if best[j] < best[j + 1] else best[j + 1]) for j in range(i + 1)]
    return best[0]
