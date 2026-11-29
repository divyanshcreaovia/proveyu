// builds the graph by comparing every pair of words: O(words^2 * length)
int solve(string beginWord, string endWord, vector<string>& wordList) {
    vector<string> w = wordList;
    w.push_back(beginWord);
    int n = w.size(), L = beginWord.size();
    vector<vector<int>> adj(n);
    for (int i = 0; i < n; i++)
        for (int j = i + 1; j < n; j++) {
            int diff = 0;
            for (int k = 0; k < L && diff < 2; k++) diff += w[i][k] != w[j][k];
            if (diff == 1) { adj[i].push_back(j); adj[j].push_back(i); }
        }
    vector<int> dist(n, 0);
    vector<int> q{n - 1};
    dist[n - 1] = 1;
    for (size_t h = 0; h < q.size(); h++) {
        int u = q[h];
        if (w[u] == endWord && u != n - 1) return dist[u];
        for (int v : adj[u]) if (!dist[v]) { dist[v] = dist[u] + 1; q.push_back(v); }
    }
    return 0;
}
