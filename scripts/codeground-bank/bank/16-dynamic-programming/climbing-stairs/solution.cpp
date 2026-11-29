int solve(int n) {
    vector<long long> ways(n + 1, 0);
    ways[0] = 1;
    for (int i = 1; i <= n; i++) ways[i] = ways[i - 1] + (i >= 2 ? ways[i - 2] : 0);
    return (int)ways[n];
}
