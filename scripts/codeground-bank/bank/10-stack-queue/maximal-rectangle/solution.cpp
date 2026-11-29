int solve(vector<vector<int>>& grid) {
    // for every cell: the height of 1s above it and how far that height reaches left and right
    int rows = grid.size(), cols = grid[0].size(), best = 0;
    vector<int> height(cols, 0), left(cols, 0), right(cols, cols);
    for (int i = 0; i < rows; i++) {
        int curLeft = 0, curRight = cols;
        for (int j = 0; j < cols; j++) height[j] = grid[i][j] ? height[j] + 1 : 0;
        for (int j = 0; j < cols; j++) {
            if (grid[i][j]) left[j] = max(left[j], curLeft);
            else { left[j] = 0; curLeft = j + 1; }
        }
        for (int j = cols - 1; j >= 0; j--) {
            if (grid[i][j]) right[j] = min(right[j], curRight);
            else { right[j] = cols; curRight = j; }
        }
        for (int j = 0; j < cols; j++) best = max(best, (right[j] - left[j]) * height[j]);
    }
    return best;
}
