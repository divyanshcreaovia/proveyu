int robRange(vector<int>& a, int lo, int hi) {  // houses lo..hi in a row
    int prev = 0, cur = 0;
    for (int i = lo; i <= hi; i++) {
        int nxt = max(cur, prev + a[i]);
        prev = cur;
        cur = nxt;
    }
    return cur;
}
int solve(vector<int>& nums) {
    int n = nums.size();
    if (n == 1) return nums[0];
    return max(robRange(nums, 0, n - 2), robRange(nums, 1, n - 1));
}
