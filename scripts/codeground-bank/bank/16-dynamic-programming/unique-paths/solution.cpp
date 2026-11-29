int solve(int m, int n) {
    // C(m + n - 2, k) with k = min(m, n) - 1, built so every step divides exactly
    int k = min(m, n) - 1, top = m + n - 2;
    long long r = 1;
    for (int i = 1; i <= k; i++) r = r * (top - k + i) / i;
    return (int)r;
}
