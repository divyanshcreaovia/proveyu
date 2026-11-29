import sys
from functools import lru_cache


def solve(s):
    n = len(s)
    if n <= 14:
        # try every subsequence
        best = 0
        for mask in range(1, 1 << n):
            t = [s[i] for i in range(n) if mask >> i & 1]
            if len(t) > best and t == t[::-1]:
                best = len(t)
        return best
    sys.setrecursionlimit(10000)

    @lru_cache(None)
    def f(i, j):
        if i > j:
            return 0
        if i == j:
            return 1
        if s[i] == s[j]:
            return f(i + 1, j - 1) + 2
        return max(f(i + 1, j), f(i, j - 1))

    return f(0, n - 1)
