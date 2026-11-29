vector<vector<int>> solve(int n, int k) {
    vector<vector<int>> out;
    vector<int> c(k);
    for (int i = 0; i < k; i++) c[i] = i + 1;
    while (true) {
        out.push_back(c);
        int i = k - 1;                       // rightmost position that can still grow
        while (i >= 0 && c[i] == n - k + 1 + i) i--;
        if (i < 0) break;
        c[i]++;
        for (int j = i + 1; j < k; j++) c[j] = c[j - 1] + 1;
    }
    return out;
}
