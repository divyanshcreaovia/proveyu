// Bellman-Ford: up to n rounds over all edges, O(n * edges)
vector<int> solve(int n, vector<vector<int>>& edges, int src) {
    vector<long long> dist(n, LLONG_MAX);
    dist[src] = 0;
    for (int r = 0; r < n; r++) {
        bool changed = false;
        for (auto& e : edges)
            if (dist[e[0]] != LLONG_MAX && dist[e[0]] + e[2] < dist[e[1]]) { dist[e[1]] = dist[e[0]] + e[2]; changed = true; }
        if (!changed) break;
    }
    vector<int> out(n);
    for (int i = 0; i < n; i++) out[i] = dist[i] == LLONG_MAX ? -1 : (int)dist[i];
    return out;
}
