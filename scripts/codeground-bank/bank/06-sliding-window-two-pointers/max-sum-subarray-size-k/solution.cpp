int solve(vector<int>& nums, int k) {
    long long s = 0;
    for (int i = 0; i < k; i++) s += nums[i];
    long long best = s;
    for (int i = k; i < (int)nums.size(); i++) {
        s += nums[i] - nums[i - k];
        best = max(best, s);
    }
    return (int)best;
}
