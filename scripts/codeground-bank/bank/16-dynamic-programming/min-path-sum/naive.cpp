int go(vector<vector<int>>& g, int r, int c) {
    if (r == 0 && c == 0) return g[0][0];
    if (r == 0) return g[r][c] + go(g, r, c - 1);
    if (c == 0) return g[r][c] + go(g, r - 1, c);
    return g[r][c] + min(go(g, r - 1, c), go(g, r, c - 1));
}
int solve(vector<vector<int>>& grid) {
    return go(grid, grid.size() - 1, grid[0].size() - 1);
}
