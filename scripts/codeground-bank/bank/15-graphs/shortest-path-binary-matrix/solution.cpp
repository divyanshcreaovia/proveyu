int solve(vector<vector<int>>& grid) {
    int n = grid.size();
    if (grid[0][0] || grid[n - 1][n - 1]) return -1;
    vector<int> dist(n * n, 0), q{0};
    dist[0] = 1;
    for (size_t h = 0; h < q.size(); h++) {
        int r = q[h] / n, c = q[h] % n;
        for (int dr = -1; dr <= 1; dr++)
            for (int dc = -1; dc <= 1; dc++) {
                int nr = r + dr, nc = c + dc;
                if (nr < 0 || nc < 0 || nr >= n || nc >= n || grid[nr][nc] || dist[nr * n + nc]) continue;
                dist[nr * n + nc] = dist[q[h]] + 1;
                q.push_back(nr * n + nc);
            }
    }
    return dist[n * n - 1] ? dist[n * n - 1] : -1;
}
