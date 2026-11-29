int solve(string s, string t) {
    int n = s.size(), m = t.size();
    // counts modulo 2^32: the final answer is below 2^31, so it comes out exact
    vector<vector<unsigned>> dp(n + 1, vector<unsigned>(m + 1, 0));
    for (int i = 0; i <= n; i++) dp[i][0] = 1;
    for (int i = 1; i <= n; i++)
        for (int j = 1; j <= m; j++)
            dp[i][j] = dp[i - 1][j] + (s[i - 1] == t[j - 1] ? dp[i - 1][j - 1] : 0u);
    return (int)dp[n][m];
}
