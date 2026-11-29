import sys
from functools import lru_cache


def solve(s):
    sys.setrecursionlimit(10000)

    @lru_cache(None)
    def f(i, j):  # insertions for s[i..j]
        if i >= j:
            return 0
        if s[i] == s[j]:
            return f(i + 1, j - 1)
        return 1 + min(f(i + 1, j), f(i, j - 1))  # give s[i] a partner at the right end, or s[j] one at the left

    return f(0, len(s) - 1)
