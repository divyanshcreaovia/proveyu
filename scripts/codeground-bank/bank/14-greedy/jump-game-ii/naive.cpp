int solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> dp(n, INT_MAX);
    dp[0] = 0;
    for (int j = 1; j < n; j++)
        for (int i = 0; i < j; i++)
            if (i + nums[i] >= j && dp[i] + 1 < dp[j]) dp[j] = dp[i] + 1;
    return dp[n - 1];
}
