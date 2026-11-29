bool solve(vector<int>& nums) {
    int n = nums.size();
    vector<char> ok(n, 0);
    ok[0] = 1;
    for (int j = 1; j < n; j++)
        for (int i = 0; i < j; i++)
            if (ok[i] && i + nums[i] >= j) { ok[j] = 1; break; }
    return ok[n - 1];
}
