def solve(dividend, divisor):
    q = abs(dividend) // abs(divisor)
    if (dividend < 0) != (divisor < 0):
        q = -q
    return min(q, 2 ** 31 - 1)
