import sys
from functools import lru_cache


def solve(s1, s2, s3):
    if len(s1) + len(s2) != len(s3):
        return False
    sys.setrecursionlimit(10000)

    @lru_cache(None)
    def can(i, j):  # s1[i:] and s2[j:] interleave to s3[i + j:]
        if i == len(s1) and j == len(s2):
            return True
        k = i + j
        if i < len(s1) and s1[i] == s3[k] and can(i + 1, j):
            return True
        return j < len(s2) and s2[j] == s3[k] and can(i, j + 1)

    return can(0, 0)
