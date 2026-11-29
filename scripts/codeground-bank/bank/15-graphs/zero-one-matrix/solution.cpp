vector<vector<int>> solve(vector<vector<int>>& mat) {
    int r = mat.size(), c = mat[0].size();
    vector<vector<int>> dist(r, vector<int>(c, -1));
    vector<pair<int, int>> q;
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++)
            if (mat[i][j] == 0) { dist[i][j] = 0; q.push_back({i, j}); }
    int dr[] = {-1, 1, 0, 0}, dc[] = {0, 0, -1, 1};
    for (size_t h = 0; h < q.size(); h++) {
        int i = q[h].first, j = q[h].second;
        for (int k = 0; k < 4; k++) {
            int a = i + dr[k], b = j + dc[k];
            if (a >= 0 && a < r && b >= 0 && b < c && dist[a][b] < 0) {
                dist[a][b] = dist[i][j] + 1;
                q.push_back({a, b});
            }
        }
    }
    return dist;
}
