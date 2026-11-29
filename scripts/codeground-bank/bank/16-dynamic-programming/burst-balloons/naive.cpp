int go(vector<int>& v) {  // try every balloon as the next one to burst
    if (v.empty()) return 0;
    int best = 0;
    for (size_t i = 0; i < v.size(); i++) {
        int l = i > 0 ? v[i - 1] : 1, r = i + 1 < v.size() ? v[i + 1] : 1, x = v[i];
        v.erase(v.begin() + i);
        best = max(best, l * x * r + go(v));
        v.insert(v.begin() + i, x);
    }
    return best;
}
int solve(vector<int>& nums) {
    vector<int> v = nums;
    return go(v);
}
