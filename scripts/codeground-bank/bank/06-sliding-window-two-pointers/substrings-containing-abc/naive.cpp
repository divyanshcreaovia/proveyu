int solve(string s) {
    int n = s.size();
    long long total = 0;
    for (int i = 0; i < n; i++) {
        bool seen[3] = {false, false, false};
        for (int j = i; j < n; j++) {
            seen[s[j] - 'a'] = true;
            if (seen[0] && seen[1] && seen[2]) total++;
        }
    }
    return (int)total;
}
