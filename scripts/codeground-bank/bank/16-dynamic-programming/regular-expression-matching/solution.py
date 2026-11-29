from functools import lru_cache


def solve(s, p):
    n, m = len(s), len(p)

    @lru_cache(None)
    def match(i, j):  # does s[i:] match p[j:]?
        if j == m:
            return i == n
        first = i < n and p[j] in (s[i], ".")
        if j + 1 < m and p[j + 1] == "*":
            return match(i, j + 2) or (first and match(i + 1, j))
        return first and match(i + 1, j + 1)

    return match(0, 0)
