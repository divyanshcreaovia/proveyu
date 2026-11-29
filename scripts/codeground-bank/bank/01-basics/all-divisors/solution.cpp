vector<int> solve(int n) {
    vector<int> lo, hi;
    for (int i = 1; i <= n / i; i++) {
        if (n % i) continue;
        lo.push_back(i);
        if (i != n / i) hi.push_back(n / i);
    }
    lo.insert(lo.end(), hi.rbegin(), hi.rend());
    return lo;
}
