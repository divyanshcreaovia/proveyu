int solve(int n) {
    // every way to put one queen in each row (n^n), checked only at the end
    vector<int> q(n, 0);
    int cnt = 0;
    while (true) {
        bool ok = true;
        for (int i = 0; i < n && ok; i++)
            for (int j = i + 1; j < n; j++)
                if (q[i] == q[j] || abs(q[i] - q[j]) == j - i) { ok = false; break; }
        cnt += ok;
        int i = 0;
        while (i < n && ++q[i] == n) q[i++] = 0;
        if (i == n) return cnt;
    }
}
