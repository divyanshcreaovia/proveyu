int solve(string s) {
    // window: shrink from the left while it still holds all three; every start before left works
    int n = s.size(), cnt[3] = {0, 0, 0}, left = 0;
    long long total = 0;
    for (int right = 0; right < n; right++) {
        cnt[s[right] - 'a']++;
        while (cnt[0] && cnt[1] && cnt[2]) cnt[s[left++] - 'a']--;
        total += left;
    }
    return (int)total;
}
