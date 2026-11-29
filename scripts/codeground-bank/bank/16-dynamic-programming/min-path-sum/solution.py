def solve(grid):
    cols = len(grid[0])
    best = [0] * cols
    acc = 0
    for c in range(cols):
        acc += grid[0][c]
        best[c] = acc
    for row in grid[1:]:
        best[0] += row[0]
        for c in range(1, cols):
            best[c] = row[c] + (best[c] if best[c] < best[c - 1] else best[c - 1])
    return best[-1]
