def solve(board):
    g = [row[:] for row in board]

    def ok(r, c, d):
        if d in g[r] or any(g[i][c] == d for i in range(9)):
            return False
        br, bc = r // 3 * 3, c // 3 * 3
        return all(g[br + i][bc + j] != d for i in range(3) for j in range(3))

    def fill(i):
        while i < 81 and g[i // 9][i % 9]:
            i += 1
        if i == 81:
            return True
        r, c = divmod(i, 9)
        for d in range(1, 10):
            if ok(r, c, d):
                g[r][c] = d
                if fill(i + 1):
                    return True
                g[r][c] = 0
        return False

    fill(0)
    return g
