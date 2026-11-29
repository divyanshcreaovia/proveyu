vector<int> solve(int n, vector<vector<int>>& edges) {
    vector<vector<int>> adj(n);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); adj[e[1]].push_back(e[0]); }
    for (auto& a : adj) sort(a.begin(), a.end());
    vector<char> seen(n, 0);
    vector<int> order{0};
    seen[0] = 1;
    for (size_t h = 0; h < order.size(); h++)
        for (int v : adj[order[h]])
            if (!seen[v]) { seen[v] = 1; order.push_back(v); }
    return order;
}
