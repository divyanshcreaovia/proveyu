static bool isPal(const string& s, int a, int b) {  // s[a..b)
    for (--b; a < b; a++, b--)
        if (s[a] != s[b]) return false;
    return true;
}

static void dfs(const string& s, int i, vector<string>& cur, vector<vector<string>>& out) {
    if (i == (int)s.size()) { out.push_back(cur); return; }
    for (int len = 1; i + len <= (int)s.size(); len++) {
        if (!isPal(s, i, i + len)) continue;
        cur.push_back(s.substr(i, len));
        dfs(s, i + len, cur, out);
        cur.pop_back();
    }
}

vector<vector<string>> solve(string s) {
    vector<vector<string>> out;
    vector<string> cur;
    dfs(s, 0, cur, out);
    return out;
}
