int solve(vector<int>& nums) {
    int n = nums.size();
    // values outside 1..n do not matter: replace them by n + 1, then mark value v as present by making nums[v - 1] negative
    for (int& x : nums) if (x <= 0 || x > n) x = n + 1;
    for (int i = 0; i < n; i++) {
        int v = abs(nums[i]);
        if (v <= n && nums[v - 1] > 0) nums[v - 1] = -nums[v - 1];
    }
    for (int i = 0; i < n; i++) if (nums[i] > 0) return i + 1;
    return n + 1;
}
