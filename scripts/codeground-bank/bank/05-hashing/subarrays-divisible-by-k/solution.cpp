int solve(vector<int>& nums, int k) {
    unordered_map<int, long long> seen;
    seen[0] = 1;
    long long s = 0, total = 0;
    for (int v : nums) {
        s += v;
        int r = (int) (((s % k) + k) % k);
        total += seen[r]++;
    }
    return (int) total;
}
