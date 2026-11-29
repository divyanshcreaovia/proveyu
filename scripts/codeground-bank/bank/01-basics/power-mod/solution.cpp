int solve(int a, int b) {
    const long long M = 1000000007LL;
    long long r = 1, x = a % M;
    for (; b > 0; b >>= 1) {
        if (b & 1) r = r * x % M;
        x = x * x % M;
    }
    return (int)r;
}
