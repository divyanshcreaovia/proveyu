def solve(n):
    if n <= 10**6:
        return sum(bin(i).count("1") for i in range(1, n + 1))
    # large n: bit k is set in the numbers whose value mod 2^(k+1) is at least 2^k; count them per full block and the tail
    total = 0
    for k in range(32):
        p = 1 << k
        full, rest = divmod(n + 1, 2 * p)
        total += full * p + max(0, rest - p)
    return total
