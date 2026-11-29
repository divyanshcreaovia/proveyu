int solve(int eggs, int floors) {
    vector<vector<int>> dp(eggs + 1, vector<int>(floors + 1, 0));
    for (int f = 1; f <= floors; f++) dp[1][f] = f;
    for (int e = 2; e <= eggs; e++)
        for (int f = 1; f <= floors; f++) {
            int best = INT_MAX;
            for (int x = 1; x <= f; x++) best = min(best, 1 + max(dp[e - 1][x - 1], dp[e][f - x]));
            dp[e][f] = best;
        }
    return dp[eggs][floors];
}
