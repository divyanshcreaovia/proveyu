int go(vector<int>& nums, int i) {
    if (i >= (int)nums.size()) return 0;
    return max(go(nums, i + 1), nums[i] + go(nums, i + 2));
}
int solve(vector<int>& nums) {
    return go(nums, 0);
}
