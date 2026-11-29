int go(vector<vector<int>>& g, int i, int j) {
    int r = g.size(), c = g[0].size();
    if (i >= r || j >= c || g[i][j] == 1) return 0;
    if (i == r - 1 && j == c - 1) return 1;
    return go(g, i + 1, j) + go(g, i, j + 1);
}
int solve(vector<vector<int>>& grid) {
    return go(grid, 0, 0);
}
