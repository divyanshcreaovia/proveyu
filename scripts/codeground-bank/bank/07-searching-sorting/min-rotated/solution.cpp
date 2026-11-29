int solve(vector<int>& nums) {
    int lo = 0, hi = (int)nums.size() - 1;
    if (nums[lo] <= nums[hi]) return nums[lo];       // not rotated
    while (hi - lo > 1) {                            // invariant: nums[lo] >= nums[0] > nums[hi]
        int mid = lo + (hi - lo) / 2;
        if (nums[mid] >= nums[0]) lo = mid; else hi = mid;
    }
    return nums[hi];
}
