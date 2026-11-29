int solve(int dividend, int divisor) {
    long long a = llabs((long long) dividend), b = llabs((long long) divisor), q = 0;
    while (a >= b) { a -= b; q++; }
    if ((dividend < 0) != (divisor < 0)) q = -q;
    return q > INT_MAX ? INT_MAX : (int) q;
}
