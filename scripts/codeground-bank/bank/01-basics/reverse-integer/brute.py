def solve(n):
    s = str(abs(n))[::-1]
    v = int(s) if n >= 0 else -int(s)
    return v if -2 ** 31 <= v <= 2 ** 31 - 1 else 0
