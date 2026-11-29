from functools import lru_cache


def solve(nums):
    # top-down: in the open range (i, j) some balloon k is burst last, next to i and j
    v = [1] + list(nums) + [1]

    @lru_cache(None)
    def go(i, j):
        return max([go(i, k) + go(k, j) + v[i] * v[k] * v[j] for k in range(i + 1, j)] or [0])

    return go(0, len(v) - 1)
