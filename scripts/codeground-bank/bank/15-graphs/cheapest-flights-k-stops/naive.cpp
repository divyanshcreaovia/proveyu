// try every route of at most k + 1 flights: exponential
int best;
void go(vector<vector<pair<int, int>>>& g, int u, int dst, int cost, int left) {
    if (u == dst) { if (best < 0 || cost < best) best = cost; return; }
    if (left == 0) return;
    for (auto& e : g[u]) go(g, e.first, dst, cost + e.second, left - 1);
}
int solve(int n, vector<vector<int>>& flights, int src, int dst, int k) {
    vector<vector<pair<int, int>>> g(n);
    for (auto& f : flights) g[f[0]].push_back({f[1], f[2]});
    best = -1;
    go(g, src, dst, 0, k + 1);
    return best;
}
