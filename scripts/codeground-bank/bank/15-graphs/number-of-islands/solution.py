def solve(grid):
    rows, cols = len(grid), len(grid[0])
    seen = [[c == "0" for c in row] for row in grid]
    count = 0
    for i in range(rows):
        for j in range(cols):
            if seen[i][j]:
                continue
            count += 1
            seen[i][j] = True
            stack = [(i, j)]
            while stack:
                r, c = stack.pop()
                for nr, nc in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1)):
                    if 0 <= nr < rows and 0 <= nc < cols and not seen[nr][nc]:
                        seen[nr][nc] = True
                        stack.append((nr, nc))
    return count
