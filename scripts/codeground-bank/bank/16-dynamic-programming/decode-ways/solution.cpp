int solve(string s) {
    int n = s.size();
    vector<long long> dp(n + 1, 0);  // dp[i]: decodings of the first i digits
    dp[0] = 1;
    for (int i = 1; i <= n; i++) {
        if (s[i - 1] != '0') dp[i] += dp[i - 1];
        if (i >= 2) {
            int two = (s[i - 2] - '0') * 10 + (s[i - 1] - '0');
            if (s[i - 2] != '0' && two <= 26) dp[i] += dp[i - 2];
        }
    }
    return (int)dp[n];
}
