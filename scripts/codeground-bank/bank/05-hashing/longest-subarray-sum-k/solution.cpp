int solve(vector<int>& nums, int k) {
    // first index of every prefix sum, found by sorting the prefix sums
    int n = nums.size();
    vector<pair<long long, int>> p(n + 1);
    p[0] = {0, 0};
    long long s = 0;
    for (int i = 0; i < n; i++) { s += nums[i]; p[i + 1] = {s, i + 1}; }
    vector<pair<long long, int>> sorted_p(p);
    sort(sorted_p.begin(), sorted_p.end());
    int best = 0;
    for (int i = 0; i <= n; i++) {
        long long want = p[i].first - k;
        auto it = lower_bound(sorted_p.begin(), sorted_p.end(), make_pair(want, INT_MIN));
        if (it != sorted_p.end() && it->first == want && it->second < i) best = max(best, i - it->second);
    }
    return best;
}
