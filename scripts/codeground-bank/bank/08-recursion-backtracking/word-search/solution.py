from collections import Counter


def solve(board, word):
    rows, cols = len(board), len(board[0])
    have = Counter("".join(board))
    need = Counter(word)
    if any(have[ch] < c for ch, c in need.items()):
        return False
    if have[word[-1]] < have[word[0]]:
        word = word[::-1]          # start from the rarer end: fewer starting cells
    grid = [list(r) for r in board]
    L = len(word)

    def dfs(r, c, i):
        if grid[r][c] != word[i]:
            return False
        if i == L - 1:
            return True
        grid[r][c] = "#"
        for a, b in ((r + 1, c), (r - 1, c), (r, c + 1), (r, c - 1)):
            if 0 <= a < rows and 0 <= b < cols and dfs(a, b, i + 1):
                grid[r][c] = word[i]
                return True
        grid[r][c] = word[i]
        return False

    return any(dfs(r, c, 0) for r in range(rows) for c in range(cols))
