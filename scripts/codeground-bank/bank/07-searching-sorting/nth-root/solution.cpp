// 1 if x^n > m, 0 if equal, -1 if smaller (stops before it can overflow)
static int cmpPow(long long x, int n, long long m) {
    long long p = 1;
    for (int i = 0; i < n; i++) {
        if (p > m / x) return 1;
        p *= x;
    }
    return p == m ? 0 : (p > m ? 1 : -1);
}

int solve(int n, int m) {
    long long lo = 1, hi = m;
    while (lo <= hi) {
        long long x = lo + (hi - lo) / 2;
        int c = cmpPow(x, n, m);
        if (c == 0) return (int)x;
        if (c < 0) lo = x + 1; else hi = x - 1;
    }
    return -1;
}
