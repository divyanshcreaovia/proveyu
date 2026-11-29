import sys
from functools import lru_cache


def solve(grid):
    sys.setrecursionlimit(10000)
    r, c = len(grid), len(grid[0])

    @lru_cache(None)
    def ways(i, j):  # paths from (i, j) to the bottom-right cell
        if i >= r or j >= c or grid[i][j] == 1:
            return 0
        if i == r - 1 and j == c - 1:
            return 1
        return ways(i + 1, j) + ways(i, j + 1)

    return ways(0, 0)
