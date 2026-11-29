vector<vector<int>> solve(int k, int n) {
    vector<vector<int>> out;
    for (int mask = 0; mask < (1 << 9); mask++) {
        if (__builtin_popcount(mask) != k) continue;
        int sum = 0;
        vector<int> c;
        for (int d = 1; d <= 9; d++)
            if (mask >> (d - 1) & 1) { sum += d; c.push_back(d); }
        if (sum == n) out.push_back(c);
    }
    sort(out.begin(), out.end());
    return out;
}
