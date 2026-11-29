// try every possible effort in increasing order with a BFS each: O(cells^2)
int solve(vector<vector<int>>& heights) {
    int r = heights.size(), c = heights[0].size();
    vector<int> cands{0};
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++) {
            if (i + 1 < r) cands.push_back(abs(heights[i][j] - heights[i + 1][j]));
            if (j + 1 < c) cands.push_back(abs(heights[i][j] - heights[i][j + 1]));
        }
    sort(cands.begin(), cands.end());
    cands.erase(unique(cands.begin(), cands.end()), cands.end());
    int dr[] = {-1, 1, 0, 0}, dc[] = {0, 0, -1, 1};
    for (int lim : cands) {
        vector<char> seen(r * c, 0);
        vector<int> q{0};
        seen[0] = 1;
        for (size_t h = 0; h < q.size(); h++) {
            int i = q[h] / c, j = q[h] % c;
            for (int k = 0; k < 4; k++) {
                int a = i + dr[k], b = j + dc[k];
                if (a >= 0 && a < r && b >= 0 && b < c && !seen[a * c + b] && abs(heights[a][b] - heights[i][j]) <= lim) {
                    seen[a * c + b] = 1;
                    q.push_back(a * c + b);
                }
            }
        }
        if (seen[r * c - 1]) return lim;
    }
    return -1;
}
