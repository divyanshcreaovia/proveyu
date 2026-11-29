int solve(int n) {
    int s = 0;
    for (; n > 0; n /= 10) s += n % 10;
    return s;
}
