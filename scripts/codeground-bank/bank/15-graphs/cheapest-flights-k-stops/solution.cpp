int solve(int n, vector<vector<int>>& flights, int src, int dst, int k) {
    const int INF = INT_MAX / 2;
    vector<int> dist(n, INF);
    dist[src] = 0;
    for (int r = 0; r <= k; r++) {
        vector<int> nd = dist;
        bool changed = false;
        for (auto& f : flights)
            if (dist[f[0]] < INF && dist[f[0]] + f[2] < nd[f[1]]) { nd[f[1]] = dist[f[0]] + f[2]; changed = true; }
        dist.swap(nd);
        if (!changed) break;
    }
    return dist[dst] >= INF ? -1 : dist[dst];
}
