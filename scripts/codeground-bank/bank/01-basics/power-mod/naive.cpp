int solve(int a, int b) {
    const long long M = 1000000007LL;
    long long r = 1 % M, x = a % M;
    for (int i = 0; i < b; i++) r = r * x % M;
    return (int)r;
}
