vector<vector<int>> solve(vector<vector<int>>& matrix) {
    int r = matrix.size(), c = matrix[0].size();
    vector<char> row(r, 0), col(c, 0);
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++)
            if (matrix[i][j] == 0) row[i] = col[j] = 1;
    for (int i = 0; i < r; i++)
        for (int j = 0; j < c; j++)
            if (row[i] || col[j]) matrix[i][j] = 0;
    return matrix;
}
