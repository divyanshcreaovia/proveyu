vector<int> solve(int n, vector<vector<int>>& edges) {
    // each step scans all nodes for the smallest one with in-degree 0: O(n^2)
    vector<vector<int>> adj(n);
    vector<int> indeg(n, 0);
    for (auto& e : edges) { adj[e[0]].push_back(e[1]); indeg[e[1]]++; }
    vector<char> used(n, 0);
    vector<int> order;
    for (int step = 0; step < n; step++) {
        int u = -1;
        for (int i = 0; i < n; i++) if (!used[i] && indeg[i] == 0) { u = i; break; }
        used[u] = 1;
        order.push_back(u);
        for (int v : adj[u]) indeg[v]--;
    }
    return order;
}
