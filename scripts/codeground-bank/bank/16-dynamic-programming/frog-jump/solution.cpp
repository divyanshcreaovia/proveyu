int solve(vector<int>& heights) {
    int n = heights.size();
    vector<long long> dp(n, 0);
    for (int i = 1; i < n; i++) {
        dp[i] = dp[i - 1] + abs(heights[i] - heights[i - 1]);
        if (i >= 2) dp[i] = min(dp[i], dp[i - 2] + abs(heights[i] - heights[i - 2]));
    }
    return (int)dp[n - 1];
}
