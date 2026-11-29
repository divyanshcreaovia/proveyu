string solve(string a, string b) {
    if (a.size() < b.size()) swap(a, b);
    string r = a;
    int carry = 0;
    for (int i = (int) a.size() - 1, j = (int) b.size() - 1; i >= 0; i--, j--) {
        int t = (a[i] - '0') + (j >= 0 ? b[j] - '0' : 0) + carry;
        r[i] = (char) ('0' + t % 2);
        carry = t / 2;
    }
    if (carry) r.insert(r.begin(), '1');
    return r;
}
