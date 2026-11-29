def solve(text, pattern):
    m = len(pattern)
    f = [0] * m
    k = 0
    for i in range(1, m):
        while k and pattern[i] != pattern[k]:
            k = f[k - 1]
        if pattern[i] == pattern[k]:
            k += 1
        f[i] = k
    out = []
    k = 0
    for i, c in enumerate(text):
        while k and c != pattern[k]:
            k = f[k - 1]
        if c == pattern[k]:
            k += 1
        if k == m:
            out.append(i - m + 1)
            k = f[k - 1]
    return out if out else [-1]
