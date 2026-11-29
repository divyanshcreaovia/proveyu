vector<vector<int>> solve(vector<int>& nums) {
    vector<int> a = nums;
    sort(a.begin(), a.end());
    int n = a.size();
    set<vector<int>> seen;
    for (int mask = 1; mask < (1 << n); mask++) {
        vector<int> s;
        for (int i = 0; i < n; i++)
            if (mask >> i & 1) s.push_back(a[i]);
        seen.insert(s);
    }
    return vector<vector<int>>(seen.begin(), seen.end());
}
