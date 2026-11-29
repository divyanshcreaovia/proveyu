vector<int> solve(int n, vector<vector<int>>& edges, int src) {
    // Bellman-Ford style: relax every edge until nothing changes, O(n * edges)
    const int INF = INT_MAX;
    vector<int> d(n, INF);
    d[src] = 0;
    bool changed = true;
    while (changed) {
        changed = false;
        for (auto& e : edges) {
            int u = e[0], v = e[1];
            if (d[u] != INF && d[u] + 1 < d[v]) { d[v] = d[u] + 1; changed = true; }
            if (d[v] != INF && d[v] + 1 < d[u]) { d[u] = d[v] + 1; changed = true; }
        }
    }
    for (int& x : d) if (x == INF) x = -1;
    return d;
}
