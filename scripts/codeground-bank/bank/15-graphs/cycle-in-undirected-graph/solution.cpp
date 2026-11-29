bool solve(int n, vector<vector<int>>& edges) {
    // iterative DFS remembering the parent: reaching a visited node that is not the parent closes a cycle
    vector<vector<int>> adj(n);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); adj[e[1]].push_back(e[0]); }
    vector<int> par(n, -2);
    for (int s = 0; s < n; s++) {
        if (par[s] != -2) continue;
        par[s] = -1;
        vector<int> st{s};
        while (!st.empty()) {
            int u = st.back(); st.pop_back();
            for (int v : adj[u]) {
                if (v == par[u]) continue;
                if (par[v] != -2) return true;
                par[v] = u;
                st.push_back(v);
            }
        }
    }
    return false;
}
