// breadth-first over the states (i, j): i letters of s1 and j letters of s2 used, matching s3[0..i+j)
bool solve(string s1, string s2, string s3) {
    int n = s1.size(), m = s2.size();
    if (n + m != (int)s3.size()) return false;
    vector<vector<char>> seen(n + 1, vector<char>(m + 1, 0));
    queue<pair<int, int>> q;
    q.push({0, 0});
    seen[0][0] = 1;
    while (!q.empty()) {
        int i = q.front().first, j = q.front().second;
        q.pop();
        if (i == n && j == m) return true;
        if (i < n && s1[i] == s3[i + j] && !seen[i + 1][j]) { seen[i + 1][j] = 1; q.push({i + 1, j}); }
        if (j < m && s2[j] == s3[i + j] && !seen[i][j + 1]) { seen[i][j + 1] = 1; q.push({i, j + 1}); }
    }
    return false;
}
