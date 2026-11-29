vector<int> solve(vector<int>& nums, int k) {
    unordered_map<int, int> cnt;
    for (int x : nums) cnt[x]++;
    vector<pair<int, int>> v;  // (-count, value)
    for (auto& p : cnt) v.push_back({-p.second, p.first});
    partial_sort(v.begin(), v.begin() + k, v.end());
    vector<int> out;
    for (int i = 0; i < k; i++) out.push_back(v[i].second);
    return out;
}
