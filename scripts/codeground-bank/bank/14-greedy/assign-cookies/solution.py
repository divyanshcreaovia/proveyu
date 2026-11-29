def solve(g, s):
    g = sorted(g)
    s = sorted(s)
    i = 0
    for c in s:
        if i < len(g) and c >= g[i]:
            i += 1
    return i
