int solve(vector<int>& nums) {
    // the largest product is a prefix or a suffix product of some zero-free run (or 0)
    long long best = LLONG_MIN, p = 1;
    int n = nums.size();
    for (int i = 0; i < n; i++) {
        p *= nums[i];
        best = max(best, p);
        if (p == 0) p = 1;
    }
    p = 1;
    for (int i = n - 1; i >= 0; i--) {
        p *= nums[i];
        best = max(best, p);
        if (p == 0) p = 1;
    }
    return (int)best;
}
