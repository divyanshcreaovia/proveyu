import itertools


def solve(n):
    s = "1"
    for _ in range(n - 1):
        s = "".join(str(len(list(g))) + d for d, g in itertools.groupby(s))
    return s
