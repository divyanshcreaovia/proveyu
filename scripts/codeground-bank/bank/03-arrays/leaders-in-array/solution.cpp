vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> sufmax(n + 1, INT_MIN);  // sufmax[i] = max of nums[i..]
    for (int i = n - 1; i >= 0; i--) sufmax[i] = max(sufmax[i + 1], nums[i]);
    vector<int> out;
    for (int i = 0; i < n; i++)
        if (i == n - 1 || nums[i] > sufmax[i + 1]) out.push_back(nums[i]);
    return out;
}
