vector<int> solve(string s, string p) {
    int m = p.size(), n = s.size();
    int need[26] = {0};
    for (char c : p) need[c - 'a']++;
    vector<int> out;
    for (int i = 0; i + m <= n; i++) {
        int have[26] = {0};
        for (int j = i; j < i + m; j++) have[s[j] - 'a']++;
        bool same = true;
        for (int c = 0; c < 26; c++) if (have[c] != need[c]) same = false;
        if (same) out.push_back(i);
    }
    return out;
}
