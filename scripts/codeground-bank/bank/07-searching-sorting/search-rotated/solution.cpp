int solve(vector<int>& nums, int x) {
    int n = nums.size();
    // find the rotation point (index of the minimum), then binary search the right part
    int lo = 0, hi = n - 1;
    while (lo < hi) {
        int mid = lo + (hi - lo) / 2;
        if (nums[mid] > nums[hi]) lo = mid + 1; else hi = mid;
    }
    int p = lo;
    int l = 0, r = n - 1;
    while (l <= r) {
        int m = l + (r - l) / 2;
        int v = nums[(m + p) % n];
        if (v == x) return (m + p) % n;
        if (v < x) l = m + 1; else r = m - 1;
    }
    return -1;
}
