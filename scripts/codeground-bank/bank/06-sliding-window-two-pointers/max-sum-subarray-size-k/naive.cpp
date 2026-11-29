int solve(vector<int>& nums, int k) {
    int n = nums.size();
    long long best = LLONG_MIN;
    for (int i = 0; i + k <= n; i++) {
        long long s = 0;
        for (int j = i; j < i + k; j++) s += nums[j];
        best = max(best, s);
    }
    return (int)best;
}
