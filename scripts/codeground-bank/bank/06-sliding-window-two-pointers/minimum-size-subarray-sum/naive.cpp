int solve(int target, vector<int>& nums) {
    int n = nums.size(), best = 0;
    for (int i = 0; i < n; i++) {
        long long s = 0;
        for (int j = i; j < n; j++) {
            s += nums[j];
            if (s >= target) {
                if (best == 0 || j - i + 1 < best) best = j - i + 1;
                break;
            }
        }
    }
    return best;
}
