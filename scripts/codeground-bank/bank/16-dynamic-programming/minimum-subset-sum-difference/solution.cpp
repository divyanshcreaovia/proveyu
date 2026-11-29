int solve(vector<int>& nums) {
    int total = 0;
    for (int x : nums) total += x;
    vector<char> dp(total + 1, 0);
    dp[0] = 1;
    for (int x : nums)
        for (int s = total; s >= x; s--)
            if (dp[s - x]) dp[s] = 1;
    int best = total;
    for (int s = 0; s <= total; s++)
        if (dp[s]) best = min(best, abs(total - 2 * s));
    return best;
}
