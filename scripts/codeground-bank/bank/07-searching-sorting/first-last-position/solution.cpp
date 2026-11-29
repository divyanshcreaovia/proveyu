vector<int> solve(vector<int>& nums, int x) {
    int n = nums.size();
    int lo = 0, hi = n;                       // first index with nums[i] >= x
    while (lo < hi) { int mid = lo + (hi - lo) / 2; if (nums[mid] < x) lo = mid + 1; else hi = mid; }
    if (lo == n || nums[lo] != x) return {-1, -1};
    int first = lo;
    lo = first; hi = n;                       // first index with nums[i] > x
    while (lo < hi) { int mid = lo + (hi - lo) / 2; if (nums[mid] <= x) lo = mid + 1; else hi = mid; }
    return {first, lo - 1};
}
