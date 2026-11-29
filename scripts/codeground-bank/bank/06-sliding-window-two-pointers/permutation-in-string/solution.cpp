bool solve(string s1, string s2) {
    int m = s1.size(), n = s2.size();
    if (m > n) return false;
    int cnt[26] = {0};
    for (char c : s1) cnt[c - 'a']++;
    // window [left, right): cnt[c] = needed - in window; never below 0
    int left = 0;
    for (int right = 0; right < n; right++) {
        int c = s2[right] - 'a';
        cnt[c]--;
        while (cnt[c] < 0) cnt[s2[left++] - 'a']++;
        if (right - left + 1 == m) return true;
    }
    return false;
}
