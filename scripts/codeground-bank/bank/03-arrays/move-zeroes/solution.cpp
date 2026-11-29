vector<int> solve(vector<int>& nums) {
    size_t k = 0;
    for (size_t i = 0; i < nums.size(); i++)
        if (nums[i] != 0) nums[k++] = nums[i];
    while (k < nums.size()) nums[k++] = 0;
    return nums;
}
