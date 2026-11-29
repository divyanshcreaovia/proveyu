int solve(vector<int>& nums, int k) {
    int n = nums.size(), total = 0;
    for (int i = 0; i < n; i++) {
        long long s = 0;
        for (int j = i; j < n; j++) {
            s += nums[j];
            if (s % k == 0) total++;
        }
    }
    return total;
}
