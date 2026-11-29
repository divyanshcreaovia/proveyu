def solve(heights):
    r, c = len(heights), len(heights[0])
    cands = {0}
    for i in range(r):
        for j in range(c):
            if i + 1 < r:
                cands.add(abs(heights[i][j] - heights[i + 1][j]))
            if j + 1 < c:
                cands.add(abs(heights[i][j] - heights[i][j + 1]))
    for limit in sorted(cands):
        seen = {(0, 0)}
        stack = [(0, 0)]
        while stack:
            i, j = stack.pop()
            for a, b in ((i - 1, j), (i + 1, j), (i, j - 1), (i, j + 1)):
                if 0 <= a < r and 0 <= b < c and (a, b) not in seen and abs(heights[a][b] - heights[i][j]) <= limit:
                    seen.add((a, b))
                    stack.append((a, b))
        if (r - 1, c - 1) in seen:
            return limit
