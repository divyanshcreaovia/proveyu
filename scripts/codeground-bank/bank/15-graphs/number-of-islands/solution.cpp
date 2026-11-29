int findRoot(vector<int>& p, int x) {
    while (p[x] != x) { p[x] = p[p[x]]; x = p[x]; }
    return x;
}

int solve(vector<string>& grid) {
    int rows = grid.size(), cols = grid[0].size();
    vector<int> p(rows * cols);
    int count = 0;
    for (int i = 0; i < rows * cols; i++) p[i] = i;
    for (int i = 0; i < rows; i++)
        for (int j = 0; j < cols; j++) {
            if (grid[i][j] != '1') continue;
            count++;
            int a = i * cols + j;
            if (i > 0 && grid[i - 1][j] == '1') {
                int x = findRoot(p, a), y = findRoot(p, a - cols);
                if (x != y) { p[x] = y; count--; }
            }
            if (j > 0 && grid[i][j - 1] == '1') {
                int x = findRoot(p, a), y = findRoot(p, a - 1);
                if (x != y) { p[x] = y; count--; }
            }
        }
    return count;
}
