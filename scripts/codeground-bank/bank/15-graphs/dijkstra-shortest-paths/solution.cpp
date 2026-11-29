vector<int> solve(int n, vector<vector<int>>& edges, int src) {
    vector<vector<pair<int, int>>> g(n);
    for (auto& e : edges) g[e[0]].push_back({e[1], e[2]});
    vector<int> dist(n, -1);
    priority_queue<pair<int, int>, vector<pair<int, int>>, greater<pair<int, int>>> pq;
    vector<char> done(n, 0);
    dist[src] = 0;
    pq.push({0, src});
    while (!pq.empty()) {
        int d = pq.top().first, u = pq.top().second;
        pq.pop();
        if (done[u]) continue;
        done[u] = 1;
        for (auto& p : g[u]) {
            int v = p.first, nd = d + p.second;
            if (dist[v] < 0 || nd < dist[v]) { dist[v] = nd; pq.push({nd, v}); }
        }
    }
    return dist;
}
