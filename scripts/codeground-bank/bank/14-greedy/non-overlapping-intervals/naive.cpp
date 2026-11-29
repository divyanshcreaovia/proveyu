int solve(vector<vector<int>>& intervals) {
    int n = intervals.size();
    vector<vector<int>> v = intervals;
    sort(v.begin(), v.end());
    vector<int> dp(n, 1);  // longest chain of non-overlapping intervals ending with interval i
    int best = 0;
    for (int i = 0; i < n; i++) {
        for (int j = 0; j < i; j++)
            if (v[j][1] <= v[i][0] && dp[j] + 1 > dp[i]) dp[i] = dp[j] + 1;
        best = max(best, dp[i]);
    }
    return n - best;
}
