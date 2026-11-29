int solve(string s) {
    int cnt[128] = {0};
    int best = 0, left = 0;
    for (int right = 0; right < (int) s.size(); right++) {
        unsigned char c = s[right];
        cnt[c]++;
        while (cnt[c] > 1) cnt[(unsigned char) s[left++]]--;
        best = max(best, right - left + 1);
    }
    return best;
}
