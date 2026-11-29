def solve(board):
    # for every O, search whether it can reach the border through O cells
    rows, cols = len(board), len(board[0])
    out = []
    for i in range(rows):
        row = ""
        for j in range(cols):
            if board[i][j] == "X":
                row += "X"
                continue
            seen, stack, escapes = {(i, j)}, [(i, j)], False
            while stack:
                r, c = stack.pop()
                if r in (0, rows - 1) or c in (0, cols - 1):
                    escapes = True
                    break
                for nb in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1)):
                    if nb not in seen and board[nb[0]][nb[1]] == "O":
                        seen.add(nb)
                        stack.append(nb)
            row += "O" if escapes else "X"
        out.append(row)
    return out
