void dfsVisit(int u, vector<vector<int>>& adj, vector<char>& seen, vector<int>& order) {
    seen[u] = 1;
    order.push_back(u);
    for (int v : adj[u])
        if (!seen[v]) dfsVisit(v, adj, seen, order);
}

vector<int> solve(int n, vector<vector<int>>& edges) {
    vector<vector<int>> adj(n);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); adj[e[1]].push_back(e[0]); }
    for (auto& a : adj) sort(a.begin(), a.end());
    vector<char> seen(n, 0);
    vector<int> order;
    dfsVisit(0, adj, seen, order);
    return order;
}
