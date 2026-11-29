vector<int> solve(string text, string pattern) {
    // Z-function of pattern + '#' + text
    string s = pattern + "#" + text;
    int n = s.size(), m = pattern.size();
    vector<int> z(n, 0), out;
    for (int i = 1, l = 0, r = 0; i < n; i++) {
        if (i < r) z[i] = min(r - i, z[i - l]);
        while (i + z[i] < n && s[z[i]] == s[i + z[i]]) z[i]++;
        if (i + z[i] > r) { l = i; r = i + z[i]; }
        if (i > m && z[i] >= m) out.push_back(i - m - 1);
    }
    if (out.empty()) out.push_back(-1);
    return out;
}
