int solve(int left, int right) {
    int acc = left;
    for (long long x = left + 1LL; x <= right; x++) acc &= (int) x;
    return acc;
}
