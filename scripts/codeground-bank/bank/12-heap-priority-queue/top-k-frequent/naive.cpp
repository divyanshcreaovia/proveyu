vector<int> solve(vector<int>& nums, int k) {
    vector<int> vals = nums;
    sort(vals.begin(), vals.end());
    vals.erase(unique(vals.begin(), vals.end()), vals.end());
    vector<pair<int, int>> v;
    for (int x : vals) {
        int c = 0;
        for (int y : nums) c += (y == x);
        v.push_back({-c, x});
    }
    sort(v.begin(), v.end());
    vector<int> out;
    for (int i = 0; i < k; i++) out.push_back(v[i].second);
    return out;
}
