def solve(dividend, divisor):
    neg = (dividend < 0) != (divisor < 0)
    a, b = abs(dividend), abs(divisor)
    q = 0
    while a >= b:
        k = 0
        while a >= (b << (k + 1)):
            k += 1
        a -= b << k
        q += 1 << k
    if neg:
        q = -q
    return min(q, 2 ** 31 - 1)
