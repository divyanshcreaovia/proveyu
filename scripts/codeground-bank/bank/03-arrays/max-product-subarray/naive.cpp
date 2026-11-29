int solve(vector<int>& nums) {
    int n = nums.size();
    long long best = nums[0];
    for (int i = 0; i < n; i++) {
        long long p = 1;
        for (int j = i; j < n; j++) {
            p *= nums[j];
            if (p > best) best = p;
        }
    }
    return (int)best;
}
