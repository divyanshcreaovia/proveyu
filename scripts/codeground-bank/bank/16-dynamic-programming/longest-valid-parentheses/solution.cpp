int solve(string s) {
    int n = s.size(), best = 0;
    vector<int> dp(n, 0);  // dp[i] = length of the longest valid substring ending at i
    for (int i = 1; i < n; i++) {
        if (s[i] != ')') continue;
        if (s[i - 1] == '(') {
            dp[i] = (i >= 2 ? dp[i - 2] : 0) + 2;
        } else {
            int j = i - dp[i - 1] - 1;  // the character that must be the matching "("
            if (j >= 0 && s[j] == '(') dp[i] = dp[i - 1] + 2 + (j >= 1 ? dp[j - 1] : 0);
        }
        best = max(best, dp[i]);
    }
    return best;
}
