int solve(int n, vector<vector<int>>& edges) {
    // Prim with a heap
    vector<vector<pair<int, int>>> g(n);
    for (auto& e : edges) { g[e[0]].push_back({e[2], e[1]}); g[e[1]].push_back({e[2], e[0]}); }
    vector<char> in(n, 0);
    priority_queue<pair<int, int>, vector<pair<int, int>>, greater<pair<int, int>>> pq;
    pq.push({0, 0});
    int total = 0;
    while (!pq.empty()) {
        int w = pq.top().first, u = pq.top().second;
        pq.pop();
        if (in[u]) continue;
        in[u] = 1;
        total += w;
        for (auto& p : g[u]) if (!in[p.second]) pq.push(p);
    }
    return total;
}
