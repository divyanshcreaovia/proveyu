bool solve(string s) {
    // two scans: left to right treating '*' as '(' (never too many ')'), right to left treating '*' as ')'
    int bal = 0;
    for (char c : s) {
        bal += (c == ')') ? -1 : 1;
        if (bal < 0) return false;
    }
    bal = 0;
    for (int i = (int)s.size() - 1; i >= 0; i--) {
        bal += (s[i] == '(') ? -1 : 1;
        if (bal < 0) return false;
    }
    return true;
}
