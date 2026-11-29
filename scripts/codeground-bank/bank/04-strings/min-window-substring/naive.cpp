string solve(string s, string t) {
    int need[128] = {0};
    int total = t.size(), n = s.size(), bestLen = INT_MAX, bestStart = 0;
    for (unsigned char c : t) need[c]++;
    for (int i = 0; i < n; i++) {
        int have[128] = {0}, got = 0;
        for (int j = i; j < n && j - i + 1 < bestLen; j++) {
            unsigned char c = s[j];
            if (++have[c] <= need[c]) got++;
            if (got == total) { bestLen = j - i + 1; bestStart = i; break; }
        }
    }
    return bestLen == INT_MAX ? "" : s.substr(bestStart, bestLen);
}
