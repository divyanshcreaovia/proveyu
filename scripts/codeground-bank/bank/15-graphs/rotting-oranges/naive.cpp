int solve(vector<vector<int>>& grid) {
    // simulate minute by minute over the whole grid: O(minutes * cells)
    vector<vector<int>> g = grid;
    int rows = g.size(), cols = g[0].size(), minutes = 0;
    while (true) {
        vector<pair<int, int>> rot;
        for (int i = 0; i < rows; i++)
            for (int j = 0; j < cols; j++)
                if (g[i][j] == 1 && ((i > 0 && g[i - 1][j] == 2) || (i + 1 < rows && g[i + 1][j] == 2) ||
                                     (j > 0 && g[i][j - 1] == 2) || (j + 1 < cols && g[i][j + 1] == 2)))
                    rot.push_back({i, j});
        if (rot.empty()) break;
        for (auto& p : rot) g[p.first][p.second] = 2;
        minutes++;
    }
    for (auto& row : g) for (int x : row) if (x == 1) return -1;
    return minutes;
}
