bool solve(vector<int>& nums) {
    int total = 0;
    for (int x : nums) total += x;
    if (total % 2) return false;
    int half = total / 2;
    vector<char> dp(half + 1, 0);
    dp[0] = 1;
    for (int x : nums)
        for (int s = half; s >= x; s--)
            if (dp[s - x]) dp[s] = 1;
    return dp[half];
}
