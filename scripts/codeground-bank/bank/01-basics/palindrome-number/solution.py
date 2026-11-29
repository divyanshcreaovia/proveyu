def solve(n):
    if n < 0:
        return False
    rev, m = 0, n
    while m:
        rev = rev * 10 + m % 10
        m //= 10
    return rev == n
