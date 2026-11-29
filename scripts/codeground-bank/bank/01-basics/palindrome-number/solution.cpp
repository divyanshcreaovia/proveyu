bool solve(int n) {
    if (n < 0 || (n % 10 == 0 && n != 0)) return false;
    int half = 0;
    while (n > half) { half = half * 10 + n % 10; n /= 10; }
    return n == half || n == half / 10;
}
