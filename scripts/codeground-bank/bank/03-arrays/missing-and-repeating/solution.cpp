vector<int> solve(vector<int>& nums) {
    // mark value v as seen by negating nums[v - 1]
    vector<int> a = nums;
    int n = a.size(), rep = -1, miss = -1;
    for (int i = 0; i < n; i++) {
        int v = abs(a[i]);
        if (a[v - 1] < 0) rep = v;
        else a[v - 1] = -a[v - 1];
    }
    for (int i = 0; i < n; i++) if (a[i] > 0) miss = i + 1;
    return {rep, miss};
}
