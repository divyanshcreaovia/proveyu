bool solve(string s, string t) {
    int i = (int)s.size() - 1, j = (int)t.size() - 1;
    while (true) {
        int skip = 0;
        while (i >= 0 && (s[i] == '#' || skip > 0)) { skip += s[i] == '#' ? 1 : -1; i--; }
        skip = 0;
        while (j >= 0 && (t[j] == '#' || skip > 0)) { skip += t[j] == '#' ? 1 : -1; j--; }
        if (i < 0 || j < 0) return i < 0 && j < 0;
        if (s[i] != t[j]) return false;
        i--; j--;
    }
}
