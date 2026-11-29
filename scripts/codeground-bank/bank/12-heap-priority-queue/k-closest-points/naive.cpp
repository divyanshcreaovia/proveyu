vector<vector<int>> solve(vector<vector<int>>& points, int k) {
    int n = points.size();
    vector<bool> used(n, false);
    vector<vector<int>> out;
    for (int t = 0; t < k; t++) {
        int b = -1;
        long long bd = 0;
        for (int i = 0; i < n; i++) {
            if (used[i]) continue;
            long long d = (long long)points[i][0] * points[i][0] + (long long)points[i][1] * points[i][1];
            if (b < 0 || d < bd || (d == bd && points[i] < points[b])) { b = i; bd = d; }
        }
        used[b] = true;
        out.push_back(points[b]);
    }
    return out;
}
