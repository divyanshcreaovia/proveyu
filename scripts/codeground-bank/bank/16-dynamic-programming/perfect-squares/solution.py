from math import isqrt


def solve(n):
    # Lagrange: every n is a sum of 4 squares; Legendre: exactly the numbers 4^a (8b + 7) need all 4
    r = isqrt(n)
    if r * r == n:
        return 1
    m = n
    while m % 4 == 0:
        m //= 4
    if m % 8 == 7:
        return 4
    i = 1
    while i * i <= n:
        rest = n - i * i
        q = isqrt(rest)
        if q * q == rest:
            return 2
        i += 1
    return 3
