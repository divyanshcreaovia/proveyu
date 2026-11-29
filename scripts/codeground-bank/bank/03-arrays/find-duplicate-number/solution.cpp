int solve(vector<int>& nums) {
    // binary search on the value: if more than m values are <= m, the duplicate is <= m
    int n = (int)nums.size() - 1, lo = 1, hi = n;
    while (lo < hi) {
        int m = lo + (hi - lo) / 2, cnt = 0;
        for (int x : nums) if (x <= m) cnt++;
        if (cnt > m) hi = m; else lo = m + 1;
    }
    return lo;
}
