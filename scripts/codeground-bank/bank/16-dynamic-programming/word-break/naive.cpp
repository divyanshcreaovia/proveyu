bool go(const string& s, vector<string>& words, int i) {
    if (i == (int)s.size()) return true;
    for (const string& w : words)
        if (s.compare(i, w.size(), w) == 0 && go(s, words, i + w.size())) return true;
    return false;
}
bool solve(string s, vector<string>& wordDict) {
    return go(s, wordDict, 0);
}
