vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> res;
    for (int i = 0; i < n; i++) {
        int c = 0;
        for (int j = 0; j < n; j++) if (nums[j] == nums[i]) c++;
        if (c > n / 3 && find(res.begin(), res.end(), nums[i]) == res.end()) res.push_back(nums[i]);
    }
    sort(res.begin(), res.end());
    return res;
}
