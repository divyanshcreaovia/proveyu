vector<int> solve(vector<int>& nums) {
    int k = 0;
    for (size_t i = 0; i < nums.size(); i++)
        if (i == 0 || nums[i] != nums[k - 1]) nums[k++] = nums[i];
    nums.resize(k);
    return nums;
}
