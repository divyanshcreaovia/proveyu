int solve(vector<int>& nums) {
    int n = nums.size();
    vector<array<int, 2>> t(1, {0, 0});
    t.reserve((size_t) n * 31 + 1);
    int best = 0;
    for (int x : nums) {
        int u = 0;
        for (int b = 30; b >= 0; b--) {
            int c = (x >> b) & 1;
            if (!t[u][c]) { t[u][c] = t.size(); t.push_back({0, 0}); }
            u = t[u][c];
        }
        int v = 0, cur = 0;
        for (int b = 30; b >= 0; b--) {
            int c = (x >> b) & 1;
            if (t[v][c ^ 1]) { cur |= 1 << b; v = t[v][c ^ 1]; }
            else v = t[v][c];
        }
        best = max(best, cur);
    }
    return best;
}
