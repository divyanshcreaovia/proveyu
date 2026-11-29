bool solve(int n, vector<vector<int>>& edges) {
    // from every node, search whether it can reach itself: O(n * (n + edges))
    vector<vector<int>> adj(n);
    for (auto& e : edges) adj[e[0]].push_back(e[1]);
    for (int s = 0; s < n; s++) {
        vector<char> seen(n, 0);
        vector<int> st(adj[s].begin(), adj[s].end());
        while (!st.empty()) {
            int x = st.back(); st.pop_back();
            if (x == s) return true;
            if (seen[x]) continue;
            seen[x] = 1;
            for (int y : adj[x]) st.push_back(y);
        }
    }
    return false;
}
