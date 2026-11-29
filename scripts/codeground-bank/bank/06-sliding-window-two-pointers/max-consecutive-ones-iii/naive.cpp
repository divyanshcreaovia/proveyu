int solve(vector<int>& nums, int k) {
    int n = nums.size(), best = 0;
    for (int i = 0; i < n; i++) {
        int zeros = 0;
        for (int j = i; j < n; j++) {
            if (nums[j] == 0) zeros++;
            if (zeros > k) break;
            best = max(best, j - i + 1);
        }
    }
    return best;
}
