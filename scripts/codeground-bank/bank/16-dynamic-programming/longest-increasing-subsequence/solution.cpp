int solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> tails;  // tails[k] = smallest last value of an increasing subsequence of length k + 1
    for (int i = 0; i < n; i++) {
        int lo = 0, hi = tails.size();
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (tails[mid] < nums[i]) lo = mid + 1; else hi = mid;
        }
        if (lo == (int)tails.size()) tails.push_back(nums[i]); else tails[lo] = nums[i];
    }
    return tails.size();
}
