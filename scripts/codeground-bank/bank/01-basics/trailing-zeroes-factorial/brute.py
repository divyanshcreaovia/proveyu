def digit_sum(n, base):
    s = 0
    while n:
        s += n % base
        n //= base
    return s


def solve(n):
    # a trailing zero needs one factor 2 and one factor 5; the exponent of a prime p in n! is (n - digit sum of n in base p) / (p - 1)
    twos = n - digit_sum(n, 2)
    fives = (n - digit_sum(n, 5)) // 4
    return min(twos, fives)
