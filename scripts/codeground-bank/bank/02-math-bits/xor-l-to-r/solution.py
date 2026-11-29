def upto(n):
    return (n, 1, n + 1, 0)[n % 4]


def solve(l, r):
    return upto(r) ^ upto(l - 1)
