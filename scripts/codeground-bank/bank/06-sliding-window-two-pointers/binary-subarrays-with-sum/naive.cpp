int solve(vector<int>& nums, int goal) {
    int n = nums.size();
    long long total = 0;
    for (int i = 0; i < n; i++) {
        int s = 0;
        for (int j = i; j < n; j++) {
            s += nums[j];
            if (s > goal) break;
            if (s == goal) total++;
        }
    }
    return (int)total;
}
