string solve(int n, int k) {
    vector<bool> taken(n + 1, false);
    string out;
    k--;
    for (int pos = 0; pos < n; pos++) {
        int block = 1;
        for (int i = 2; i <= n - 1 - pos; i++) block *= i;
        int skip = k / block;
        k %= block;
        for (int d = 1; d <= n; d++) {
            if (taken[d]) continue;
            if (skip-- == 0) { taken[d] = true; out += char('0' + d); break; }
        }
    }
    return out;
}
