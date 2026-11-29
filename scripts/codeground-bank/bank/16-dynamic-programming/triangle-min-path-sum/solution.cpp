// top-down: dp[j] = smallest sum of a path from the top to cell j of the current row
int solve(vector<vector<int>>& triangle) {
    int n = triangle.size();
    vector<int> dp(1, triangle[0][0]);
    for (int i = 1; i < n; i++) {
        vector<int> nd(i + 1);
        for (int j = 0; j <= i; j++) {
            int best = INT_MAX;
            if (j < i) best = min(best, dp[j]);
            if (j > 0) best = min(best, dp[j - 1]);
            nd[j] = best + triangle[i][j];
        }
        dp = nd;
    }
    return *min_element(dp.begin(), dp.end());
}
