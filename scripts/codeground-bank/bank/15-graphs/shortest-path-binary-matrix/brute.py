def solve(grid):
    # relax every open cell from its 8 neighbours until nothing changes
    n = len(grid)
    INF = float("inf")
    d = [[INF] * n for _ in range(n)]
    if grid[0][0] == 0:
        d[0][0] = 1
    changed = True
    while changed:
        changed = False
        for r in range(n):
            for c in range(n):
                if grid[r][c]:
                    continue
                for nr in range(r - 1, r + 2):
                    for nc in range(c - 1, c + 2):
                        if 0 <= nr < n and 0 <= nc < n and d[nr][nc] + 1 < d[r][c]:
                            d[r][c] = d[nr][nc] + 1
                            changed = True
    return -1 if d[n - 1][n - 1] == INF else d[n - 1][n - 1]
