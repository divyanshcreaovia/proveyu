vector<int> solve(int n) {
    vector<int> res(1, 0);
    for (int b = 0; b < n; b++)
        for (int i = (int) res.size() - 1; i >= 0; i--) res.push_back(res[i] | (1 << b));
    return res;
}
