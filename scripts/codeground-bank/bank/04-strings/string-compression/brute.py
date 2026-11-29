import itertools


def solve(s):
    out = ""
    for c, g in itertools.groupby(s):
        k = len(list(g))
        out += c + (str(k) if k > 1 else "")
    return out
