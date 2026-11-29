def solve(grid):
    r, c = len(grid), len(grid[0])
    seen = [[False] * c for _ in range(r)]
    best = 0
    for si in range(r):
        for sj in range(c):
            if grid[si][sj] == 1 and not seen[si][sj]:
                seen[si][sj] = True
                stack, area = [(si, sj)], 0
                while stack:
                    i, j = stack.pop()
                    area += 1
                    for a, b in ((i - 1, j), (i + 1, j), (i, j - 1), (i, j + 1)):
                        if 0 <= a < r and 0 <= b < c and grid[a][b] == 1 and not seen[a][b]:
                            seen[a][b] = True
                            stack.append((a, b))
                best = max(best, area)
    return best
