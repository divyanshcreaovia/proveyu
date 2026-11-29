bool solve(int n, vector<vector<int>>& edges, int m) {
    // every one of the m^n colorings
    vector<int> c(n, 0);
    while (true) {
        bool ok = true;
        for (auto& e : edges)
            if (c[e[0]] == c[e[1]]) { ok = false; break; }
        if (ok) return true;
        int i = 0;
        while (i < n && ++c[i] == m) c[i++] = 0;
        if (i == n) return false;
    }
}
