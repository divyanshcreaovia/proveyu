int solve(vector<int>& nums, int k) {
    int n = nums.size();
    long long total = 0;
    vector<int> cnt(n + 1);
    for (int i = 0; i < n; i++) {
        fill(cnt.begin(), cnt.end(), 0);
        int d = 0;
        for (int j = i; j < n; j++) {
            if (cnt[nums[j]]++ == 0) d++;
            if (d > k) break;
            if (d == k) total++;
        }
    }
    return (int)total;
}
