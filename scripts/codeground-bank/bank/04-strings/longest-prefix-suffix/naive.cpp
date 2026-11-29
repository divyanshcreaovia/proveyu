int solve(string s) {
    int n = s.size();
    for (int k = n - 1; k > 0; k--) {
        int i = 0;
        while (i < k && s[i] == s[n - k + i]) i++;
        if (i == k) return k;
    }
    return 0;
}
