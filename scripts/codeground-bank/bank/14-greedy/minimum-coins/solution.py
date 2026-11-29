def solve(v):
    out = []
    for c in (1000, 500, 100, 50, 20, 10, 5, 2, 1):
        while v >= c:
            out.append(c)
            v -= c
    return out
