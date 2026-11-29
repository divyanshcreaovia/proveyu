string solve(int n) {
    string s;
    long long m = n;
    while (m > 0) {
        long long r = (m - 1) % 26;
        s += char('A' + r);
        m = (m - 1) / 26;
    }
    reverse(s.begin(), s.end());
    return s;
}
