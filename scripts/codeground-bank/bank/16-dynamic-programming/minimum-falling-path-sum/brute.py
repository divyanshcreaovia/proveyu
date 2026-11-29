from functools import lru_cache


def solve(matrix):
    # the definition, top-down: the best path from cell (i, j) to the bottom
    n = len(matrix)

    @lru_cache(None)
    def go(i, j):
        if i == n - 1:
            return matrix[i][j]
        return matrix[i][j] + min(go(i + 1, k) for k in (j - 1, j, j + 1) if 0 <= k < n)

    return min(go(0, j) for j in range(n))
