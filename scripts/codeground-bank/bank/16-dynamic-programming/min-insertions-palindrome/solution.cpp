// the letters of a longest palindromic subsequence (= LCS of s and its reverse) stay; every other letter needs a partner
int solve(string s) {
    string r(s.rbegin(), s.rend());
    int n = s.size();
    vector<vector<int>> L(n + 1, vector<int>(n + 1, 0));
    for (int i = 1; i <= n; i++)
        for (int j = 1; j <= n; j++)
            L[i][j] = s[i - 1] == r[j - 1] ? L[i - 1][j - 1] + 1 : max(L[i - 1][j], L[i][j - 1]);
    return n - L[n][n];
}
