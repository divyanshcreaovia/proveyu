int solve(int l, int r) {
    int x = 0;
    for (long long v = l; v <= r; v++) x ^= (int) v;
    return x;
}
