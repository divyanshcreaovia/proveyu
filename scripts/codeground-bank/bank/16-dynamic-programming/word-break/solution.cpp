bool solve(string s, vector<string>& wordDict) {
    int n = s.size();
    vector<char> reach(n + 1, 0);  // reach[i]: some split covers s[0..i)
    reach[0] = 1;
    for (int i = 0; i < n; i++) {
        if (!reach[i]) continue;
        for (const string& w : wordDict)
            if (i + (int)w.size() <= n && s.compare(i, w.size(), w) == 0) reach[i + w.size()] = 1;
    }
    return reach[n];
}
