bool solve(string s1, string s2) {
    int m = s1.size(), n = s2.size();
    int need[26] = {0};
    for (char c : s1) need[c - 'a']++;
    for (int i = 0; i + m <= n; i++) {
        int have[26] = {0};
        for (int j = i; j < i + m; j++) have[s2[j] - 'a']++;
        bool same = true;
        for (int c = 0; c < 26; c++) if (have[c] != need[c]) same = false;
        if (same) return true;
    }
    return false;
}
