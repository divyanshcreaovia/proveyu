bool paint(int u, int c, vector<vector<int>>& adj, vector<int>& color) {
    color[u] = c;
    for (int v : adj[u]) {
        if (color[v] == c) return false;
        if (color[v] < 0 && !paint(v, 1 - c, adj, color)) return false;
    }
    return true;
}

bool solve(int n, vector<vector<int>>& edges) {
    vector<vector<int>> adj(n);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); adj[e[1]].push_back(e[0]); }
    vector<int> color(n, -1);
    for (int s = 0; s < n; s++)
        if (color[s] < 0 && !paint(s, 0, adj, color)) return false;
    return true;
}
