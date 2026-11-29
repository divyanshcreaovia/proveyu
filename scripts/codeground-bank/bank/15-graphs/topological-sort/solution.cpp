vector<int> solve(int n, vector<vector<int>>& edges) {
    vector<vector<int>> adj(n);
    vector<int> indeg(n, 0);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); indeg[e[1]]++; }
    set<int> ready;
    for (int i = 0; i < n; i++) if (!indeg[i]) ready.insert(i);
    vector<int> order;
    while (!ready.empty()) {
        int u = *ready.begin();
        ready.erase(ready.begin());
        order.push_back(u);
        for (int v : adj[u]) if (--indeg[v] == 0) ready.insert(v);
    }
    return order;
}
