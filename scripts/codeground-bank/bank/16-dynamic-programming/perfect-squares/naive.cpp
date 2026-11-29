int go(int n) {
    if (n == 0) return 0;
    int best = INT_MAX;
    for (int j = 1; j * j <= n; j++) best = min(best, go(n - j * j) + 1);
    return best;
}
int solve(int n) {
    return go(n);
}
