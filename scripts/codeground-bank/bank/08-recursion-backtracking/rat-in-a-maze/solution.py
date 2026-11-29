def solve(maze):
    n = len(maze)
    out = []
    if maze[0][0] == 0 or maze[n - 1][n - 1] == 0:
        return out
    seen = [[False] * n for _ in range(n)]
    moves = (("D", 1, 0), ("L", 0, -1), ("R", 0, 1), ("U", -1, 0))  # alphabetical, so paths come out sorted
    path = []

    def go(r, c):
        if r == n - 1 and c == n - 1:
            out.append("".join(path))
            return
        seen[r][c] = True
        for ch, dr, dc in moves:
            a, b = r + dr, c + dc
            if 0 <= a < n and 0 <= b < n and maze[a][b] == 1 and not seen[a][b]:
                path.append(ch)
                go(a, b)
                path.pop()
        seen[r][c] = False

    go(0, 0)
    return out
