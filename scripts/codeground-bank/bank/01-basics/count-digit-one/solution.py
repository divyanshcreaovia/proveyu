def solve(n):
    total, p = 0, 1
    while p <= n:
        high, cur, low = n // (p * 10), n // p % 10, n % p
        if cur == 0:
            total += high * p
        elif cur == 1:
            total += high * p + low + 1
        else:
            total += (high + 1) * p
        p *= 10
    return total
