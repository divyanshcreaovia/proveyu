string solve(string s) {
    // Manacher on s: find the longest palindrome that starts at index 0
    int n = s.size();
    string t = "^#";
    for (char c : s) { t += c; t += '#'; }
    t += '$';
    int m = t.size();
    vector<int> p(m, 0);
    int c = 0, r = 0, best = 1;
    for (int i = 1; i < m - 1; i++) {
        if (i < r) p[i] = min(r - i, p[2 * c - i]);
        while (t[i + p[i] + 1] == t[i - p[i] - 1]) p[i]++;
        if (i + p[i] > r) { c = i; r = i + p[i]; }
        if (i - p[i] == 1) best = max(best, p[i]);  // the palindrome reaches the start of s
    }
    string add = s.substr(best);
    reverse(add.begin(), add.end());
    return add + s;
}
