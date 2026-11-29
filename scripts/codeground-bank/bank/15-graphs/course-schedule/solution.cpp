bool solve(int n, vector<vector<int>>& prerequisites) {
    // iterative DFS colouring: 0 = new, 1 = on the current path, 2 = finished
    vector<vector<int>> adj(n);
    for (auto& r : prerequisites) adj[r[1]].push_back(r[0]);
    vector<int> color(n, 0), idx(n, 0);
    for (int s = 0; s < n; s++) {
        if (color[s]) continue;
        vector<int> st{s};
        color[s] = 1;
        while (!st.empty()) {
            int u = st.back();
            if (idx[u] == (int)adj[u].size()) { color[u] = 2; st.pop_back(); continue; }
            int v = adj[u][idx[u]++];
            if (color[v] == 1) return false;
            if (color[v] == 0) { color[v] = 1; st.push_back(v); }
        }
    }
    return true;
}
