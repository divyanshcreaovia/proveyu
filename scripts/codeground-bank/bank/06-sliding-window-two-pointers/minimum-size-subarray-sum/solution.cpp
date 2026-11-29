int solve(int target, vector<int>& nums) {
    int n = nums.size(), best = n + 1, left = 0;
    long long s = 0;
    for (int right = 0; right < n; right++) {
        s += nums[right];
        while (s >= target) {
            best = min(best, right - left + 1);
            s -= nums[left++];
        }
    }
    return best > n ? 0 : best;
}
