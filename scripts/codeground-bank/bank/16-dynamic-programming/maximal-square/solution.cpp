int solve(vector<vector<int>>& matrix) {
    int r = matrix.size(), c = matrix[0].size(), best = 0;
    vector<vector<int>> dp(r + 1, vector<int>(c + 1, 0));
    for (int i = 1; i <= r; i++)
        for (int j = 1; j <= c; j++)
            if (matrix[i - 1][j - 1] == 1) {
                dp[i][j] = 1 + min(dp[i - 1][j - 1], min(dp[i - 1][j], dp[i][j - 1]));
                best = max(best, dp[i][j]);
            }
    return best * best;
}
