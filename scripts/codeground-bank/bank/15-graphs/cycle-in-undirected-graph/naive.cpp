bool solve(int n, vector<vector<int>>& edges) {
    // for every edge, check with a BFS whether its ends stay connected without it: O(edges * (n + edges))
    int m = edges.size();
    vector<vector<pair<int, int>>> adj(n);
    for (int i = 0; i < m; i++) { adj[edges[i][0]].push_back({edges[i][1], i}); adj[edges[i][1]].push_back({edges[i][0], i}); }
    for (int i = 0; i < m; i++) {
        vector<char> seen(n, 0);
        vector<int> q{edges[i][0]};
        seen[edges[i][0]] = 1;
        for (size_t h = 0; h < q.size(); h++)
            for (auto& p : adj[q[h]])
                if (p.second != i && !seen[p.first]) { seen[p.first] = 1; q.push_back(p.first); }
        if (seen[edges[i][1]]) return true;
    }
    return false;
}
