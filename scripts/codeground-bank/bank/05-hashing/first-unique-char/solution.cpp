int solve(string s) {
    int cnt[26] = {0};
    for (char c : s) cnt[c - 'a']++;
    for (size_t i = 0; i < s.size(); i++)
        if (cnt[s[i] - 'a'] == 1) return i;
    return -1;
}
