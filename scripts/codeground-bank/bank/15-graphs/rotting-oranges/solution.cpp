int solve(vector<vector<int>>& grid) {
    int rows = grid.size(), cols = grid[0].size();
    vector<int> dist(rows * cols, -1), q;
    for (int i = 0; i < rows; i++)
        for (int j = 0; j < cols; j++)
            if (grid[i][j] == 2) { dist[i * cols + j] = 0; q.push_back(i * cols + j); }
    int best = 0;
    int dr[4] = {1, -1, 0, 0}, dc[4] = {0, 0, 1, -1};
    for (size_t h = 0; h < q.size(); h++) {
        int r = q[h] / cols, c = q[h] % cols;
        for (int d = 0; d < 4; d++) {
            int nr = r + dr[d], nc = c + dc[d];
            if (nr < 0 || nc < 0 || nr >= rows || nc >= cols || grid[nr][nc] != 1 || dist[nr * cols + nc] >= 0) continue;
            dist[nr * cols + nc] = dist[q[h]] + 1;
            best = max(best, dist[nr * cols + nc]);
            q.push_back(nr * cols + nc);
        }
    }
    for (int i = 0; i < rows; i++)
        for (int j = 0; j < cols; j++)
            if (grid[i][j] == 1 && dist[i * cols + j] < 0) return -1;
    return best;
}
