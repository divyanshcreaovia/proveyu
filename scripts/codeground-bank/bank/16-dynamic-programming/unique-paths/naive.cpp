int go(int r, int c) {
    if (r == 1 || c == 1) return 1;
    return go(r - 1, c) + go(r, c - 1);
}
int solve(int m, int n) {
    return go(m, n);
}
