bool solve(string s, string p) {
    int n = s.size(), m = p.size();
    // dp[i][j]: s[0..i) matches p[0..j)
    vector<vector<char>> dp(n + 1, vector<char>(m + 1, 0));
    dp[0][0] = 1;
    for (int i = 0; i <= n; i++)
        for (int j = 1; j <= m; j++) {
            if (p[j - 1] == '*') {
                dp[i][j] = dp[i][j - 2];  // the star never follows nothing, so j >= 2
                if (i > 0 && (p[j - 2] == '.' || p[j - 2] == s[i - 1])) dp[i][j] = dp[i][j] || dp[i - 1][j];
            } else if (i > 0 && (p[j - 1] == '.' || p[j - 1] == s[i - 1])) {
                dp[i][j] = dp[i - 1][j - 1];
            }
        }
    return dp[n][m];
}
