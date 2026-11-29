int solve(vector<int>& nums) {
    int n = nums.size(), best = INT_MIN;
    for (int i = 0; i < n; i++) {
        int s = 0;
        for (int j = i; j < n; j++) { s += nums[j]; best = max(best, s); }
    }
    return best;
}
