int dfsArea(vector<vector<int>>& g, int i, int j) {
    if (i < 0 || j < 0 || i >= (int)g.size() || j >= (int)g[0].size() || g[i][j] != 1) return 0;
    g[i][j] = 2;
    return 1 + dfsArea(g, i - 1, j) + dfsArea(g, i + 1, j) + dfsArea(g, i, j - 1) + dfsArea(g, i, j + 1);
}
int solve(vector<vector<int>>& grid) {
    int best = 0;
    for (size_t i = 0; i < grid.size(); i++)
        for (size_t j = 0; j < grid[0].size(); j++) best = max(best, dfsArea(grid, i, j));
    return best;
}
