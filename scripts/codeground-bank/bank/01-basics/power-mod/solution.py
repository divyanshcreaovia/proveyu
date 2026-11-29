MOD = 10 ** 9 + 7


def solve(a, b):
    result, base = 1, a % MOD
    while b > 0:
        if b & 1:
            result = result * base % MOD
        base = base * base % MOD
        b >>= 1
    return result
