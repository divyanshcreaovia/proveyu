def solve(n):
    total = 0
    for k in range(31):
        block = 1 << (k + 1)
        total += (n + 1) // block * (1 << k) + max(0, (n + 1) % block - (1 << k))
    return total
