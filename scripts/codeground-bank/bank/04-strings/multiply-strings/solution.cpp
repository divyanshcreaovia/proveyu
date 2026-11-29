string solve(string a, string b) {
    int m = a.size(), n = b.size();
    // accumulate column sums first (each fits easily in long long), then carry once
    vector<long long> col(m + n, 0);
    for (int i = 0; i < m; i++)
        for (int j = 0; j < n; j++)
            col[(m - 1 - i) + (n - 1 - j)] += (a[i] - '0') * (b[j] - '0');
    string out;
    long long carry = 0;
    for (int k = 0; k < m + n; k++) {
        long long v = col[k] + carry;
        out += char('0' + v % 10);
        carry = v / 10;
    }
    while (out.size() > 1 && out.back() == '0') out.pop_back();
    reverse(out.begin(), out.end());
    return out;
}
