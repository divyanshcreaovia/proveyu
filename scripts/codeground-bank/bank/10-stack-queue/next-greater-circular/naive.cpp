vector<int> solve(vector<int>& nums) {
    int n = nums.size();
    vector<int> res(n, -1);
    for (int i = 0; i < n; i++)
        for (int d = 1; d < n; d++) {
            int x = nums[(i + d) % n];
            if (x > nums[i]) { res[i] = x; break; }
        }
    return res;
}
