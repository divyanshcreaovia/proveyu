int solve(vector<int>& nums, int k) {
    long long lo = -1, hi = 0;  // lo is too small, hi is enough
    long long mx = 0;
    for (int x : nums) { hi += x; mx = max(mx, (long long)x); }
    lo = mx - 1;
    while (hi - lo > 1) {
        long long mid = (lo + hi) / 2, cur = 0;
        int parts = 1;
        for (int x : nums) {
            if (cur + x > mid) { parts++; cur = x; }
            else cur += x;
        }
        if (parts <= k) hi = mid; else lo = mid;
    }
    return (int)hi;
}
