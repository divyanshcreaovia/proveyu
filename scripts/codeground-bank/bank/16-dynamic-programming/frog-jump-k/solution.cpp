int solve(vector<int>& heights, int k) {
    int n = heights.size();
    vector<long long> dp(n, LLONG_MAX);
    dp[0] = 0;
    for (int i = 0; i < n; i++)  // push from stone i to the next k stones
        for (int j = i + 1; j <= i + k && j < n; j++)
            dp[j] = min(dp[j], dp[i] + abs(heights[j] - heights[i]));
    return (int)dp[n - 1];
}
