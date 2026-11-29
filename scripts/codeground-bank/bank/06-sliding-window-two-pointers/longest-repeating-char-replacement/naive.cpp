int solve(string s, int k) {
    int n = s.size(), best = 0;
    for (int i = 0; i < n; i++) {
        int cnt[26] = {0}, top = 0;
        for (int j = i; j < n; j++) {
            top = max(top, ++cnt[s[j] - 'A']);
            if (j - i + 1 - top <= k) best = max(best, j - i + 1);
        }
    }
    return best;
}
