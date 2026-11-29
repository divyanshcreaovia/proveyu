string solve(string s) {
    int n = s.size(), best = 1;
    for (int k = n; k > 0; k--) {
        int i = 0;
        while (i < k / 2 && s[i] == s[k - 1 - i]) i++;
        if (i == k / 2) { best = k; break; }
    }
    string add = s.substr(best);
    reverse(add.begin(), add.end());
    return add + s;
}
