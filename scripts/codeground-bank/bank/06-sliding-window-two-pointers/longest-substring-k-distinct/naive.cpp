int solve(string s, int k) {
    int n = s.size(), best = 0;
    for (int i = 0; i < n; i++) {
        int cnt[26] = {0}, distinct = 0;
        for (int j = i; j < n; j++) {
            if (cnt[s[j] - 'a']++ == 0) distinct++;
            if (distinct > k) break;
            best = max(best, j - i + 1);
        }
    }
    return best;
}
