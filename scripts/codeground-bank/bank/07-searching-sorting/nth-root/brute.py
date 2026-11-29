def solve(n, m):
    if n == 1:
        return m
    x = 1
    while x ** n < m:
        x += 1
    return x if x ** n == m else -1
