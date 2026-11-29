int solve(vector<int>& nums) {
    int lo = 1, hi = (int)nums.size() - 2;
    while (lo <= hi) {
        int mid = lo + (hi - lo) / 2;
        if (nums[mid] > nums[mid - 1] && nums[mid] > nums[mid + 1]) return mid;
        if (nums[mid] > nums[mid - 1]) lo = mid + 1;
        else hi = mid - 1;
    }
    return -1;
}
