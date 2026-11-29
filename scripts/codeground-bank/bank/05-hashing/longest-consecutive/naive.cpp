int solve(vector<int>& nums) {
    unordered_set<long long> s(nums.begin(), nums.end());
    int best = 0;
    for (int v : nums) {
        int len = 1;
        while (s.count((long long) v + len)) len++;
        best = max(best, len);
    }
    return best;
}
