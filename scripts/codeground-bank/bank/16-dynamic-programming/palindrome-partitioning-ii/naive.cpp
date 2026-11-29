bool isPal(const string& s, int i, int j) {
    while (i < j) if (s[i++] != s[j--]) return false;
    return true;
}
int go(const string& s, int i) {  // fewest pieces for s[i..]
    if (i == (int)s.size()) return 0;
    int best = INT_MAX;
    for (int j = i; j < (int)s.size(); j++)
        if (isPal(s, i, j)) best = min(best, 1 + go(s, j + 1));
    return best;
}
int solve(string s) {
    return go(s, 0) - 1;
}
