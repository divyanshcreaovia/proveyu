vector<vector<int>> solve(int n) {
    vector<vector<int>> rows;
    for (int i = 0; i < n; i++) {
        vector<int> r(i + 1);
        long long c = 1;
        for (int j = 0; j <= i; j++) {  // C(i, j) from C(i, j - 1)
            r[j] = (int)c;
            c = c * (i - j) / (j + 1);
        }
        rows.push_back(r);
    }
    return rows;
}
