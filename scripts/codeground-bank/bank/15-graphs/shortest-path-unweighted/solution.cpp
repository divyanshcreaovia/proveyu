vector<int> solve(int n, vector<vector<int>>& edges, int src) {
    vector<int> deg(n + 1, 0), adj(2 * edges.size());
    for (auto& e : edges) { deg[e[0] + 1]++; deg[e[1] + 1]++; }
    for (int i = 0; i < n; i++) deg[i + 1] += deg[i];
    vector<int> pos(deg.begin(), deg.end() - 1);
    for (auto& e : edges) { adj[pos[e[0]]++] = e[1]; adj[pos[e[1]]++] = e[0]; }
    vector<int> dist(n, -1), q{src};
    dist[src] = 0;
    for (size_t h = 0; h < q.size(); h++) {
        int u = q[h];
        for (int k = deg[u]; k < deg[u + 1]; k++)
            if (dist[adj[k]] < 0) { dist[adj[k]] = dist[u] + 1; q.push_back(adj[k]); }
    }
    return dist;
}
