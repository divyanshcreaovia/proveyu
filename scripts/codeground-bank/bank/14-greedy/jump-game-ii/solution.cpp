int solve(vector<int>& nums) {
    int n = nums.size();
    int level = 0, cur = 0, nxt = 0, i = 0;
    while (cur < n - 1) {
        level++;
        for (; i <= cur; i++) nxt = max(nxt, i + nums[i]);
        cur = nxt;
    }
    return level;
}
