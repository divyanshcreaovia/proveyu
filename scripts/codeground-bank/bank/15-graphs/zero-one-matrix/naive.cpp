// BFS from every cell separately until it reaches a 0: O((rows * cols)^2)
vector<vector<int>> solve(vector<vector<int>>& mat) {
    int r = mat.size(), c = mat[0].size();
    vector<vector<int>> out(r, vector<int>(c, 0));
    int dr[] = {-1, 1, 0, 0}, dc[] = {0, 0, -1, 1};
    for (int si = 0; si < r; si++)
        for (int sj = 0; sj < c; sj++) {
            vector<vector<int>> d(r, vector<int>(c, -1));
            vector<pair<int, int>> q{{si, sj}};
            d[si][sj] = 0;
            for (size_t h = 0; h < q.size(); h++) {
                int i = q[h].first, j = q[h].second;
                if (mat[i][j] == 0) { out[si][sj] = d[i][j]; break; }
                for (int k = 0; k < 4; k++) {
                    int a = i + dr[k], b = j + dc[k];
                    if (a >= 0 && a < r && b >= 0 && b < c && d[a][b] < 0) { d[a][b] = d[i][j] + 1; q.push_back({a, b}); }
                }
            }
        }
    return out;
}
