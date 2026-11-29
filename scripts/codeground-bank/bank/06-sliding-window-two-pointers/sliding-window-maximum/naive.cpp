vector<int> solve(vector<int>& nums, int k) {
    int n = nums.size();
    vector<int> out;
    for (int i = 0; i + k <= n; i++) {
        int m = nums[i];
        for (int j = i + 1; j < i + k; j++) m = max(m, nums[j]);
        out.push_back(m);
    }
    return out;
}
