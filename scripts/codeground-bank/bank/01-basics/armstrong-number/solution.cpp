bool solve(int n) {
    int k = 0;
    for (int m = n; ; m /= 10) { k++; if (m < 10) break; }
    long long s = 0;
    for (int m = n; ; m /= 10) {
        long long p = 1;
        for (int i = 0; i < k; i++) p *= m % 10;
        s += p;
        if (m < 10) break;
    }
    return s == n;
}
