vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> out;
    for (int i = 0; i < n; i++) {
        bool leader = true;
        for (int j = i + 1; j < n && leader; j++)
            if (nums[j] >= nums[i]) leader = false;
        if (leader) out.push_back(nums[i]);
    }
    return out;
}
