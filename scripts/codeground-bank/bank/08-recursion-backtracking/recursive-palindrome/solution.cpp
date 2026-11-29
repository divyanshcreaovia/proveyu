bool check(const string& s, int i, int j) {
    if (i >= j) return true;
    if (s[i] != s[j]) return false;
    return check(s, i + 1, j - 1);
}

bool solve(string s) {
    return check(s, 0, (int)s.size() - 1);
}
