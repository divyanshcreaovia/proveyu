from functools import lru_cache


def solve(dims):
    # the definition, top-down: the last multiplication splits the chain i..j at k
    @lru_cache(None)
    def go(i, j):  # matrices i..j
        if i == j:
            return 0
        return min(go(i, k) + go(k + 1, j) + dims[i] * dims[k + 1] * dims[j + 1] for k in range(i, j))

    return go(0, len(dims) - 2)
