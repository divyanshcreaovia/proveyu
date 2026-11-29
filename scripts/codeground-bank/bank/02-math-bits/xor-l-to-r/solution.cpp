int solve(int l, int r) {
    // XOR of the pairs (2k, 2k + 1) is 1; handle the ends by hand
    int x = 0;
    if (l % 2 == 1) { x ^= l; l++; }
    if (l > r) return x;
    if (r % 2 == 0) { x ^= r; r--; }
    if (l > r) return x;
    long long pairs = ((long long) r - l + 1) / 2;
    if (pairs % 2 == 1) x ^= 1;
    return x;
}
