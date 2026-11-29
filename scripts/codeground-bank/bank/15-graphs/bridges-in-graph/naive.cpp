// remove every edge in turn and count the components again: O(edges * (n + edges))
int solve(int n, vector<vector<int>>& edges) {
    int m = edges.size();
    vector<vector<pair<int, int>>> adj(n);
    for (int i = 0; i < m; i++) { adj[edges[i][0]].push_back({edges[i][1], i}); adj[edges[i][1]].push_back({edges[i][0], i}); }
    auto count = [&](int skip) {
        vector<char> seen(n, 0);
        int c = 0;
        for (int s = 0; s < n; s++) {
            if (seen[s]) continue;
            c++;
            vector<int> st{s};
            seen[s] = 1;
            while (!st.empty()) {
                int u = st.back(); st.pop_back();
                for (auto& p : adj[u]) if (p.second != skip && !seen[p.first]) { seen[p.first] = 1; st.push_back(p.first); }
            }
        }
        return c;
    };
    int base = count(-1), out = 0;
    for (int i = 0; i < m; i++) if (count(i) > base) out++;
    return out;
}
