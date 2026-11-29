def solve(maze):
    # breadth-first over (cell, set of visited cells, moves so far); keep the walks that end at the target
    n = len(maze)
    if maze[0][0] == 0 or maze[n - 1][n - 1] == 0:
        return []
    done = []
    layer = [(0, 0, frozenset([(0, 0)]), "")]
    while layer:
        nxt = []
        for r, c, seen, moves in layer:
            if (r, c) == (n - 1, n - 1):
                done.append(moves)
                continue
            for ch, a, b in (("U", r - 1, c), ("D", r + 1, c), ("L", r, c - 1), ("R", r, c + 1)):
                if 0 <= a < n and 0 <= b < n and maze[a][b] == 1 and (a, b) not in seen:
                    nxt.append((a, b, seen | {(a, b)}, moves + ch))
        layer = nxt
    return sorted(done)
