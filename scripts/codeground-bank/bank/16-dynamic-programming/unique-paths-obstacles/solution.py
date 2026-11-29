def solve(grid):
    cols = len(grid[0])
    dp = [0] * cols  # dp[j]: paths to cell (i, j) of the current row
    dp[0] = 1
    for row in grid:
        for j in range(cols):
            if row[j]:
                dp[j] = 0
            elif j:
                dp[j] += dp[j - 1]
    return dp[-1]
