bool solve(vector<int>& nums) {
    for (size_t i = 1; i < nums.size(); i++)
        if (nums[i] < nums[i - 1]) return false;
    return true;
}
