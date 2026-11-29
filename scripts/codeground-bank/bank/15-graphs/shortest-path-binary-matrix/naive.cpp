int solve(vector<vector<int>>& grid) {
    // relax every open cell from its 8 neighbours, sweep after sweep, until nothing changes: O(sweeps * n^2)
    int n = grid.size();
    const int INF = INT_MAX / 2;
    vector<vector<int>> d(n, vector<int>(n, INF));
    if (!grid[0][0]) d[0][0] = 1;
    bool changed = true;
    while (changed) {
        changed = false;
        for (int r = 0; r < n; r++)
            for (int c = 0; c < n; c++) {
                if (grid[r][c]) continue;
                for (int nr = max(0, r - 1); nr <= min(n - 1, r + 1); nr++)
                    for (int nc = max(0, c - 1); nc <= min(n - 1, c + 1); nc++)
                        if (d[nr][nc] + 1 < d[r][c]) { d[r][c] = d[nr][nc] + 1; changed = true; }
            }
    }
    return d[n - 1][n - 1] >= INF ? -1 : d[n - 1][n - 1];
}
