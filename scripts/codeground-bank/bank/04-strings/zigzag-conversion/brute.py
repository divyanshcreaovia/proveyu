def solve(s, numRows):
    # draw the zigzag in a grid, then read it row by row
    grid = [[None] * len(s) for _ in range(numRows)]
    r, c, down = 0, 0, True
    for ch in s:
        grid[r][c] = ch
        if numRows == 1:
            c += 1
        elif down:
            if r == numRows - 1:
                down = False
                r, c = r - 1, c + 1
            else:
                r += 1
        else:
            if r == 0:
                down = True
                r += 1
            else:
                r, c = r - 1, c + 1
    return "".join(ch for row in grid for ch in row if ch is not None)
