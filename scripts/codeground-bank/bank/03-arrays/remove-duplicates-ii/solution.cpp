vector<int> solve(vector<int>& nums) {
    vector<int> res;
    int run = 0;
    for (size_t i = 0; i < nums.size(); i++) {
        run = (i > 0 && nums[i] == nums[i - 1]) ? run + 1 : 1;
        if (run <= 2) res.push_back(nums[i]);
    }
    return res;
}
