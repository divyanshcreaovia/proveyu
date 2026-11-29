vector<int> solve(vector<vector<int>>& matrix) {
    int r = matrix.size(), c = matrix[0].size();
    vector<vector<char>> seen(r, vector<char>(c, 0));
    int dr[4] = {0, 1, 0, -1}, dc[4] = {1, 0, -1, 0};
    vector<int> res;
    int i = 0, j = 0, d = 0;
    for (int k = 0; k < r * c; k++) {
        res.push_back(matrix[i][j]);
        seen[i][j] = 1;
        int ni = i + dr[d], nj = j + dc[d];
        if (ni < 0 || ni >= r || nj < 0 || nj >= c || seen[ni][nj]) {
            d = (d + 1) % 4;
            ni = i + dr[d]; nj = j + dc[d];
        }
        i = ni; j = nj;
    }
    return res;
}
