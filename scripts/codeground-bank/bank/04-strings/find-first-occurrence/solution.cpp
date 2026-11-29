int solve(string haystack, string needle) {
    int n = (int) haystack.size(), m = (int) needle.size();
    vector<int> fail(m, 0);  // KMP: longest proper border of needle[0..i]
    for (int i = 1, k = 0; i < m; i++) {
        while (k > 0 && needle[i] != needle[k]) k = fail[k - 1];
        if (needle[i] == needle[k]) k++;
        fail[i] = k;
    }
    for (int i = 0, k = 0; i < n; i++) {
        while (k > 0 && haystack[i] != needle[k]) k = fail[k - 1];
        if (haystack[i] == needle[k]) k++;
        if (k == m) return i - m + 1;
    }
    return -1;
}
