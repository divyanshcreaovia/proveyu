def solve(l, r):
    if r - l <= 10**6:
        x = 0
        for v in range(l, r + 1):
            x ^= v
        return x
    # long ranges: bit k of the answer is the parity of how many numbers in [l, r] have bit k set
    def ones(n, k):  # numbers in [0, n] with bit k set
        block = 1 << (k + 1)
        return (n + 1) // block * (1 << k) + max(0, (n + 1) % block - (1 << k))
    x = 0
    for k in range(31):
        if (ones(r, k) - ones(l - 1, k)) % 2:
            x |= 1 << k
    return x
