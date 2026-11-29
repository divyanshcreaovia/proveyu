int solve(string s, int k) {
    int n = s.size(), left = 0, best = 0, distinct = 0;
    int cnt[26] = {0};
    for (int right = 0; right < n; right++) {
        if (cnt[s[right] - 'a']++ == 0) distinct++;
        while (distinct > k) {
            if (--cnt[s[left] - 'a'] == 0) distinct--;
            left++;
        }
        best = max(best, right - left + 1);
    }
    return best;
}
