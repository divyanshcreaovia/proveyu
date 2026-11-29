vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    for (int i = 0; i < n; i++)
        for (int j = 0; j + 1 < n - i; j++)
            if (nums[j] > nums[j + 1]) swap(nums[j], nums[j + 1]);
    return nums;
}
