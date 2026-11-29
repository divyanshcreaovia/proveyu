def smallest_divisor(n):
    d = 2
    while d * d <= n:
        if n % d == 0:
            return d
        d += 1
    return n


def solve(n):
    out = []
    while n > 1:
        d = smallest_divisor(n)
        out.append(d)
        n //= d
    return out
