int solve(vector<int>& nums) {
    int n = nums.size();
    vector<long long> best(n + 1, 0);  // best[i]: most money from the first i houses
    best[1] = nums[0];
    for (int i = 2; i <= n; i++) best[i] = max(best[i - 1], best[i - 2] + nums[i - 1]);
    return (int)best[n];
}
