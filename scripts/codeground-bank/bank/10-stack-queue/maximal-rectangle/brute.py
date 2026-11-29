def solve(grid):
    r, c = len(grid), len(grid[0])
    # prefix sums; a rectangle is all 1s when its sum equals its area
    p = [[0] * (c + 1) for _ in range(r + 1)]
    for i in range(r):
        for j in range(c):
            p[i + 1][j + 1] = p[i][j + 1] + p[i + 1][j] - p[i][j] + grid[i][j]
    best = 0
    for a in range(r):
        for b in range(a + 1, r + 1):
            for x in range(c):
                for y in range(x + 1, c + 1):
                    area = (b - a) * (y - x)
                    if area > best and p[b][y] - p[a][y] - p[b][x] + p[a][x] == area:
                        best = area
    return best
