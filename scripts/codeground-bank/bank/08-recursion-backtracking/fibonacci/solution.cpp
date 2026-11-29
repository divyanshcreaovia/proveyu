int solve(int n) {
    const int MOD = 1000000007;
    static vector<int> memo;
    if ((int)memo.size() <= n) memo.assign(n + 1, -1);
    if (n < 2) return n;
    if (memo[n] >= 0) return memo[n];
    return memo[n] = (solve(n - 1) + solve(n - 2)) % MOD;
}
