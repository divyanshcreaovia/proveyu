int solve(vector<int>& nums) {
    int lo = 0, hi = (int)nums.size() - 1;
    while (lo < hi) {
        int mid = lo + (hi - lo) / 2;
        if (nums[mid] == nums[mid ^ 1]) lo = mid + 1;    // pairs are still aligned at mid: the single is to the right
        else hi = mid;
    }
    return nums[lo];
}
