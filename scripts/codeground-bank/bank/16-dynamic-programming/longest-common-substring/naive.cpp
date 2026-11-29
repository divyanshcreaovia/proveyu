// every substring of a, looked for at every position of b
int solve(string a, string b) {
    int n = a.size(), m = b.size(), best = 0;
    for (int i = 0; i < n; i++)
        for (int len = 1; i + len <= n; len++)
            for (int k = 0; k + len <= m; k++) {
                bool ok = true;
                for (int t = 0; t < len; t++)
                    if (a[i + t] != b[k + t]) { ok = false; break; }
                if (ok) { best = max(best, len); break; }
            }
    return best;
}
