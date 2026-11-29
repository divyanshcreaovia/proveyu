int solve(vector<int>& dims) {
    int n = dims.size();
    // dp[i][j]: cheapest way to multiply the matrices between borders i and j (dims[i] x ... x dims[j])
    vector<vector<long long>> dp(n, vector<long long>(n, 0));
    for (int gap = 2; gap < n; gap++)
        for (int i = 0; i + gap < n; i++) {
            int j = i + gap;
            long long best = LLONG_MAX;
            for (int k = i + 1; k < j; k++)
                best = min(best, dp[i][k] + dp[k][j] + (long long)dims[i] * dims[k] * dims[j]);
            dp[i][j] = best;
        }
    return (int)dp[0][n - 1];
}
