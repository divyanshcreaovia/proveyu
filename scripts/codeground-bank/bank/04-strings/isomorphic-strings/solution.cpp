bool solve(string s, string t) {
    if (s.size() != t.size()) return false;
    // last position (+1) where each character was seen; isomorphic iff these always agree
    vector<int> ls(256, 0), lt(256, 0);
    for (size_t i = 0; i < s.size(); i++) {
        unsigned char a = s[i], b = t[i];
        if (ls[a] != lt[b]) return false;
        ls[a] = lt[b] = (int) i + 1;
    }
    return true;
}
