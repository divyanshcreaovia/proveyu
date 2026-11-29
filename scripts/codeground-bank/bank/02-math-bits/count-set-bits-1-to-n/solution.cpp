long long solve(int n) {
    // recursion on the highest power of two 2^b <= n: the numbers below 2^b hold b * 2^(b-1) ones,
    // the numbers 2^b..n each add the top bit, and the rest is the same problem for n - 2^b
    long long m = n, total = 0;
    while (m > 0) {
        int b = 63 - __builtin_clzll(m);
        long long p = 1LL << b;
        total += (b > 0 ? (long long) b * (p >> 1) : 0) + (m - p + 1);
        m -= p;
    }
    return total;
}
