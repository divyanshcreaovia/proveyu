int n;
int go(vector<vector<int>>& m, int i, int j) {
    if (i == n - 1) return m[i][j];
    int best = go(m, i + 1, j);
    if (j > 0) best = min(best, go(m, i + 1, j - 1));
    if (j < n - 1) best = min(best, go(m, i + 1, j + 1));
    return m[i][j] + best;
}
int solve(vector<vector<int>>& matrix) {
    n = matrix.size();
    int best = INT_MAX;
    for (int j = 0; j < n; j++) best = min(best, go(matrix, 0, j));
    return best;
}
