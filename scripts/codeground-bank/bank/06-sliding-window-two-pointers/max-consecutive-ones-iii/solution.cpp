int solve(vector<int>& nums, int k) {
    int n = nums.size(), left = 0, zeros = 0, best = 0;
    for (int right = 0; right < n; right++) {
        if (nums[right] == 0) zeros++;
        while (zeros > k) {
            if (nums[left] == 0) zeros--;
            left++;
        }
        best = max(best, right - left + 1);
    }
    return best;
}
