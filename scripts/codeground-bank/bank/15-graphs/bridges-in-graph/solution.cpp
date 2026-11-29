vector<vector<pair<int, int>>> adj;
vector<int> tin, low;
int timer, bridges;
void dfs(int u, int parentEdge) {
    tin[u] = low[u] = ++timer;
    for (auto& p : adj[u]) {
        int v = p.first, e = p.second;
        if (e == parentEdge) continue;
        if (tin[v]) low[u] = min(low[u], tin[v]);
        else {
            dfs(v, e);
            low[u] = min(low[u], low[v]);
            if (low[v] > tin[u]) bridges++;
        }
    }
}
int solve(int n, vector<vector<int>>& edges) {
    adj.assign(n, {});
    for (int i = 0; i < (int)edges.size(); i++) {
        adj[edges[i][0]].push_back({edges[i][1], i});
        adj[edges[i][1]].push_back({edges[i][0], i});
    }
    tin.assign(n, 0); low.assign(n, 0);
    timer = bridges = 0;
    for (int i = 0; i < n; i++) if (!tin[i]) dfs(i, -1);
    return bridges;
}
