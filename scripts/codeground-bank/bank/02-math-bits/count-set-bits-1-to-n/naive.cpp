long long solve(int n) {
    long long total = 0;
    for (long long i = 1; i <= n; i++)
        for (long long x = i; x; x >>= 1) total += x & 1;
    return total;
}
