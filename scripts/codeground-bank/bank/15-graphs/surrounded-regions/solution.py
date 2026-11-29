def solve(board):
    rows, cols = len(board), len(board[0])
    safe = [[False] * cols for _ in range(rows)]
    stack = [(i, j) for i in range(rows) for j in range(cols)
             if (i in (0, rows - 1) or j in (0, cols - 1)) and board[i][j] == "O"]
    for i, j in stack:
        safe[i][j] = True
    while stack:
        r, c = stack.pop()
        for nr, nc in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1)):
            if 0 <= nr < rows and 0 <= nc < cols and board[nr][nc] == "O" and not safe[nr][nc]:
                safe[nr][nc] = True
                stack.append((nr, nc))
    return ["".join("O" if safe[i][j] else "X" for j in range(cols)) for i in range(rows)]
