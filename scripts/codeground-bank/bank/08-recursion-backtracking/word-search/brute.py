def solve(board, word):
    rows, cols = len(board), len(board[0])

    def walk(r, c, i, used):
        if board[r][c] != word[i]:
            return False
        if i == len(word) - 1:
            return True
        for a, b in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1)):
            if 0 <= a < rows and 0 <= b < cols and (a, b) not in used:
                if walk(a, b, i + 1, used | {(a, b)}):
                    return True
        return False

    return any(walk(r, c, 0, {(r, c)}) for r in range(rows) for c in range(cols))
