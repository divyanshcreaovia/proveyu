bool solve(vector<int>& nums, int x) {
    int lo = 0, hi = (int)nums.size() - 1;
    while (lo <= hi) {
        int mid = lo + (hi - lo) / 2;
        if (nums[mid] == x) return true;
        if (nums[lo] == nums[mid] && nums[mid] == nums[hi]) { lo++; hi--; }
        else if (nums[lo] <= nums[mid]) {
            if (nums[lo] <= x && x < nums[mid]) hi = mid - 1; else lo = mid + 1;
        } else {
            if (nums[mid] < x && x <= nums[hi]) lo = mid + 1; else hi = mid - 1;
        }
    }
    return false;
}
