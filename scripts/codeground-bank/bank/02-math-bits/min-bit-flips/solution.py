def solve(a, b):
    x = a ^ b
    c = 0
    while x:
        x &= x - 1
        c += 1
    return c
