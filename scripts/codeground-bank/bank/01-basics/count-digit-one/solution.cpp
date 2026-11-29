int solve(int n) {
    long long total = 0;
    for (long long p = 1; p <= n; p *= 10) {
        long long d = p * 10;
        total += (n / d) * p + min(max(n % d - p + 1, 0LL), p);
    }
    return (int)total;
}
