long long solve(vector<int>& nums) {
    long long n = nums.size(), total = 0;
    int cnt[31] = {0};
    for (int x : nums)
        for (int b = 0; b < 31; b++) cnt[b] += (x >> b) & 1;
    for (int b = 0; b < 31; b++) total += (long long) cnt[b] * (n - cnt[b]);
    return total;
}
