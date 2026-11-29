long long solve(vector<int>& nums, int k) {
    int n = nums.size();
    long long total = 0;
    for (int i = 0; i < n; i++) {
        int x = 0;
        for (int j = i; j < n; j++) {
            x ^= nums[j];
            if (x == k) total++;
        }
    }
    return total;
}
