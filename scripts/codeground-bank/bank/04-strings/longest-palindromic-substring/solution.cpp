string solve(string s) {
    int n = s.size(), bestStart = 0, bestLen = 0;
    for (int c = 0; c < 2 * n - 1; c++) {
        int l = c / 2, r = l + c % 2;
        while (l >= 0 && r < n && s[l] == s[r]) { l--; r++; }
        int len = r - l - 1, start = l + 1;
        if (len > bestLen || (len == bestLen && start < bestStart)) { bestLen = len; bestStart = start; }
    }
    return s.substr(bestStart, bestLen);
}
