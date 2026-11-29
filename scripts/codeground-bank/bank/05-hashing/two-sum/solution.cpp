vector<int> solve(vector<int>& nums, int target) {
    int n = nums.size();
    vector<int> idx(n);
    for (int i = 0; i < n; i++) idx[i] = i;
    sort(idx.begin(), idx.end(), [&](int a, int b) { return nums[a] < nums[b]; });
    int l = 0, r = n - 1;
    while (l < r) {
        long long s = (long long) nums[idx[l]] + nums[idx[r]];
        if (s == target) {
            int a = idx[l], b = idx[r];
            return {min(a, b), max(a, b)};
        }
        if (s < target) l++; else r--;
    }
    return {};
}
