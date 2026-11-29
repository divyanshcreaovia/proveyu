vector<int> solve(int n) {
    vector<int> row(n + 1, 0);
    row[0] = 1;
    for (int i = 1; i <= n; i++)
        for (int k = i; k >= 1; k--) row[k] += row[k - 1];
    return row;
}
