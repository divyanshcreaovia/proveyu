int solve(vector<int>& nums, int target) {
    int n = nums.size();
    // ways[i][s]: subsets of the first i numbers with sum s
    vector<vector<long long>> ways(n + 1, vector<long long>(target + 1, 0));
    ways[0][0] = 1;
    for (int i = 1; i <= n; i++) {
        int x = nums[i - 1];
        for (int s = 0; s <= target; s++) {
            ways[i][s] = ways[i - 1][s];
            if (s >= x) ways[i][s] += ways[i - 1][s - x];
        }
    }
    return (int)ways[n][target];
}
