int solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> v(n + 2, 1);
    for (int i = 0; i < n; i++) v[i + 1] = nums[i];
    // best[l][r]: coins for bursting balloons l..r (1-based in v) when v[l - 1] and v[r + 1] are still there
    vector<vector<int>> best(n + 2, vector<int>(n + 2, 0));
    for (int len = 1; len <= n; len++)
        for (int l = 1; l + len - 1 <= n; l++) {
            int r = l + len - 1, b = 0;
            for (int k = l; k <= r; k++)  // k is burst last
                b = max(b, best[l][k - 1] + best[k + 1][r] + v[l - 1] * v[k] * v[r + 1]);
            best[l][r] = b;
        }
    return best[1][n];
}
