int solve(int n) {
    if (n < 2) return n;
    return (solve(n - 1) + solve(n - 2)) % 1000000007;
}
