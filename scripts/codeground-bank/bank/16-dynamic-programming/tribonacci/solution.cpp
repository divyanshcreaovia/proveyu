int solve(int n) {
    vector<long long> t(max(n + 1, 3));
    t[0] = 0; t[1] = 1; t[2] = 1;
    for (int i = 3; i <= n; i++) t[i] = t[i - 1] + t[i - 2] + t[i - 3];
    return (int)t[n];
}
