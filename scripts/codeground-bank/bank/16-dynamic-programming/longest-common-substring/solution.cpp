// run[j]: length of the longest common suffix of a[..i] and b[..j]
int solve(string a, string b) {
    int n = a.size(), m = b.size(), best = 0;
    vector<int> run(m + 1, 0);
    for (int i = 1; i <= n; i++)
        for (int j = m; j >= 1; j--) {
            run[j] = a[i - 1] == b[j - 1] ? run[j - 1] + 1 : 0;
            best = max(best, run[j]);
        }
    return best;
}
