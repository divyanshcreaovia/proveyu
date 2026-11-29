int go(const string& s, const string& t, int i, int j) {
    if (j == (int)t.size()) return 1;
    if (i == (int)s.size()) return 0;
    int r = go(s, t, i + 1, j);
    if (s[i] == t[j]) r += go(s, t, i + 1, j + 1);
    return r;
}
int solve(string s, string t) {
    return go(s, t, 0, 0);
}
