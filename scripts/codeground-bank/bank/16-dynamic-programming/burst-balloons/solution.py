def solve(nums):
    v = [1] + list(nums) + [1]
    n = len(v)
    # dp[i][j] = best coins for bursting everything strictly between i and j; k is the last one burst there
    dp = [[0] * n for _ in range(n)]
    col = [[0] * n for _ in range(n)]  # col[j][k] = dp[k][j], to walk a column as a list
    for gap in range(2, n):
        for i in range(n - gap):
            j = i + gap
            c = v[i] * v[j]
            best = max(map(lambda a, b, x: a + b + c * x, dp[i][i + 1:j], col[j][i + 1:j], v[i + 1:j]))
            dp[i][j] = best
            col[j][i] = best
    return dp[0][n - 1]
