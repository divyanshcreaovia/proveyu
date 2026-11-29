def solve(triangle):
    n = len(triangle)
    if n <= 14:
        # every path: n - 1 choices of "same index" or "index + 1"
        best = None
        for mask in range(1 << (n - 1)):
            j, s = 0, triangle[0][0]
            for i in range(1, n):
                j += mask >> (i - 1) & 1
                s += triangle[i][j]
            if best is None or s < best:
                best = s
        return best
    memo = {}

    def f(i, j):
        if i == n - 1:
            return triangle[i][j]
        if (i, j) not in memo:
            memo[(i, j)] = triangle[i][j] + min(f(i + 1, j), f(i + 1, j + 1))
        return memo[(i, j)]

    return f(0, 0)
