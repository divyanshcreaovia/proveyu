string solve(string s, string t) {
    int cntT[128] = {0}, cntW[128] = {0};
    int distinct = 0;
    for (unsigned char c : t) if (cntT[c]++ == 0) distinct++;
    int satisfied = 0, n = s.size(), bestLen = INT_MAX, bestStart = 0;
    for (int l = 0, r = 0; r < n; r++) {
        unsigned char c = s[r];
        if (++cntW[c] == cntT[c]) satisfied++;
        while (satisfied == distinct) {
            if (r - l + 1 < bestLen) { bestLen = r - l + 1; bestStart = l; }
            unsigned char d = s[l++];
            if (cntW[d]-- == cntT[d]) satisfied--;
        }
    }
    return bestLen == INT_MAX ? "" : s.substr(bestStart, bestLen);
}
