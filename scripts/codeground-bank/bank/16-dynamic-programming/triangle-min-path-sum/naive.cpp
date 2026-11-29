int go(vector<vector<int>>& t, int i, int j) {
    if (i == (int)t.size() - 1) return t[i][j];
    return t[i][j] + min(go(t, i + 1, j), go(t, i + 1, j + 1));
}
int solve(vector<vector<int>>& triangle) {
    return go(triangle, 0, 0);
}
