vector<int> solve(int n, vector<vector<int>>& edges) {
    // scans the whole edge list for the neighbours of every node: O(n * edges)
    vector<char> seen(n, 0);
    vector<int> order{0};
    seen[0] = 1;
    for (size_t h = 0; h < order.size(); h++) {
        int u = order[h];
        vector<int> nb;
        for (auto& e : edges) {
            if (e[0] == u) nb.push_back(e[1]);
            else if (e[1] == u) nb.push_back(e[0]);
        }
        sort(nb.begin(), nb.end());
        for (int v : nb)
            if (!seen[v]) { seen[v] = 1; order.push_back(v); }
    }
    return order;
}
