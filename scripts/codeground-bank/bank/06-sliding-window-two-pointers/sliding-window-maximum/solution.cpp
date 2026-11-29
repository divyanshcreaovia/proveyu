vector<int> solve(vector<int>& nums, int k) {
    // block maxima: prefix max inside each block of k, suffix max inside each block
    int n = nums.size();
    vector<int> pre(n), suf(n), out;
    for (int i = 0; i < n; i++) pre[i] = (i % k == 0) ? nums[i] : max(pre[i - 1], nums[i]);
    for (int i = n - 1; i >= 0; i--) suf[i] = (i == n - 1 || (i + 1) % k == 0) ? nums[i] : max(suf[i + 1], nums[i]);
    for (int i = 0; i + k <= n; i++) out.push_back(max(suf[i], pre[i + k - 1]));
    return out;
}
