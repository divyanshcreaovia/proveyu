def solve(s):
    # Manacher: p[i] is the palindrome radius at centre i of ^#a#b#...#$; each centre adds (p[i] + 1) // 2 palindromes
    t = "^#" + "#".join(s) + "#$"
    n = len(t)
    p = [0] * n
    c = r = 0
    total = 0
    for i in range(1, n - 1):
        if i < r:
            p[i] = min(r - i, p[2 * c - i])
        while t[i + p[i] + 1] == t[i - p[i] - 1]:
            p[i] += 1
        if i + p[i] > r:
            c, r = i, i + p[i]
        total += (p[i] + 1) // 2
    return total
