int solve(vector<vector<int>>& grid) {
    int r = grid.size(), c = grid[0].size();
    // counts of cells that cannot reach the end may be huge: cap them (they never add into the answer)
    const long long CAP = 1LL << 62;
    vector<vector<long long>> dp(r, vector<long long>(c, 0));
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++) {
            if (grid[i][j] == 1) continue;
            if (i == 0 && j == 0) { dp[i][j] = 1; continue; }
            long long v = (i > 0 ? dp[i - 1][j] : 0) + (j > 0 ? dp[i][j - 1] : 0);
            dp[i][j] = min(v, CAP);
        }
    return (int)dp[r - 1][c - 1];
}
