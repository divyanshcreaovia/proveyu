int solve(vector<int>& nums, int x) {
    auto lower = [&](long long t) {               // first index with nums[i] >= t
        int lo = 0, hi = nums.size();
        while (lo < hi) { int mid = lo + (hi - lo) / 2; if (nums[mid] < t) lo = mid + 1; else hi = mid; }
        return lo;
    };
    return lower((long long)x + 1) - lower(x);
}
