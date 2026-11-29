int solve(vector<vector<int>>& matrix) {
    // values are small: count them, then walk to the middle one
    vector<int> cnt(2001, 0);
    long long total = 0;
    for (auto& row : matrix) for (int v : row) { cnt[v]++; total++; }
    long long seen = 0, mid = total / 2 + 1;
    for (int v = 0; v <= 2000; v++) {
        seen += cnt[v];
        if (seen >= mid) return v;
    }
    return -1;
}
