int solve(vector<int>& nums, int k) {
    int n = nums.size();
    vector<long long> p(n + 1, 0);
    for (int i = 0; i < n; i++) p[i + 1] = p[i] + nums[i];
    unordered_map<long long, int> seen;
    seen.reserve(2 * n + 2);
    long long total = 0;
    for (int i = 0; i <= n; i++) {
        auto it = seen.find(p[i] - k);
        if (it != seen.end()) total += it->second;
        seen[p[i]]++;
    }
    return (int) total;
}
