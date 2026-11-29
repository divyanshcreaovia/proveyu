def solve(grid):
    # simulate minute by minute
    g = [row[:] for row in grid]
    rows, cols = len(g), len(g[0])
    minutes = 0
    while True:
        rot = [(i, j) for i in range(rows) for j in range(cols) if g[i][j] == 1 and any(
            0 <= a < rows and 0 <= b < cols and g[a][b] == 2 for a, b in ((i + 1, j), (i - 1, j), (i, j + 1), (i, j - 1)))]
        if not rot:
            break
        for i, j in rot:
            g[i][j] = 2
        minutes += 1
    return -1 if any(1 in row for row in g) else minutes
