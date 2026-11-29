int go(const string& s, int i) {
    if (i == (int)s.size()) return 1;
    if (s[i] == '0') return 0;
    int r = go(s, i + 1);
    if (i + 1 < (int)s.size() && (s[i] - '0') * 10 + (s[i + 1] - '0') <= 26) r += go(s, i + 2);
    return r;
}
int solve(string s) {
    return go(s, 0);
}
