vector<int> solve(string s, string p) {
    int m = p.size(), n = s.size();
    vector<int> out;
    int cnt[26] = {0};
    for (char c : p) cnt[c - 'a']++;
    int left = 0;
    for (int right = 0; right < n; right++) {
        int c = s[right] - 'a';
        cnt[c]--;
        while (cnt[c] < 0) cnt[s[left++] - 'a']++;
        if (right - left + 1 == m) {
            out.push_back(left);
            cnt[s[left++] - 'a']++;
        }
    }
    return out;
}
