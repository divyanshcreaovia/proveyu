long long solve(vector<int>& nums, int k) {
    vector<int> cnt(1 << 20, 0);            // every prefix xor is below 2^20
    cnt[0] = 1;
    int x = 0;
    long long total = 0;
    for (int v : nums) {
        x ^= v;
        total += cnt[x ^ k];
        cnt[x]++;
    }
    return total;
}
