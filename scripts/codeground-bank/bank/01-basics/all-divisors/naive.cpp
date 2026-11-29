vector<int> solve(int n) {
    vector<int> d;
    for (int i = 1; i <= n; i++)
        if (n % i == 0) d.push_back(i);
    return d;
}
