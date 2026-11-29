long long solve(int n) {
    unsigned x = (unsigned) n, r = 0;
    for (int i = 0; i < 32; i++) { r = (r << 1) | (x & 1); x >>= 1; }
    return (long long) r;
}
