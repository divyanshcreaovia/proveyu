int solve(vector<int>& nums, int goal) {
    // prefix sums: count earlier prefixes equal to prefix - goal
    int n = nums.size();
    vector<int> seen(n + 2, 0);
    seen[0] = 1;
    long long total = 0;
    int pre = 0;
    for (int x : nums) {
        pre += x;
        if (pre - goal >= 0) total += seen[pre - goal];
        seen[pre]++;
    }
    return (int)total;
}
