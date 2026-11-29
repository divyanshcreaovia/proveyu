from collections import deque


def solve(mat):
    r, c = len(mat), len(mat[0])
    dist = [[-1] * c for _ in range(r)]
    q = deque()
    for i in range(r):
        for j in range(c):
            if mat[i][j] == 0:
                dist[i][j] = 0
                q.append((i, j))
    while q:
        i, j = q.popleft()
        d = dist[i][j] + 1
        for a, b in ((i - 1, j), (i + 1, j), (i, j - 1), (i, j + 1)):
            if 0 <= a < r and 0 <= b < c and dist[a][b] < 0:
                dist[a][b] = d
                q.append((a, b))
    return dist
