def solve(n):
    sign = -1 if n < 0 else 1
    m, rev = abs(n), 0
    while m:
        rev = rev * 10 + m % 10
        m //= 10
    rev *= sign
    if rev < -2 ** 31 or rev > 2 ** 31 - 1:
        return 0
    return rev
