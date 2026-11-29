int go(vector<int>& a, int i, int last) {  // houses i..last in a row, every choice tried
    if (i > last) return 0;
    return max(go(a, i + 1, last), a[i] + go(a, i + 2, last));
}
int solve(vector<int>& nums) {
    int n = nums.size();
    if (n == 1) return nums[0];
    return max(go(nums, 0, n - 2), go(nums, 1, n - 1));
}
