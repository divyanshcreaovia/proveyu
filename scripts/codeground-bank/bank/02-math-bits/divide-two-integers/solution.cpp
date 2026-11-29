int solve(int dividend, int divisor) {
    long long a = llabs((long long) dividend), b = llabs((long long) divisor), q = 0;
    for (int k = 31; k >= 0; k--) {
        if ((b << k) <= a) { a -= b << k; q |= 1LL << k; }
    }
    if ((dividend < 0) != (divisor < 0)) q = -q;
    return q > INT_MAX ? INT_MAX : (int) q;
}
