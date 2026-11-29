vector<int> solve(vector<vector<int>>& jobs) {
    // highest profit first; keep a job if the chosen set stays feasible: for every t, at most t chosen jobs are due by t
    int n = jobs.size(), D = 0;
    for (auto& j : jobs) D = max(D, j[0]);
    D = min(D, n);
    vector<vector<int>> v = jobs;
    sort(v.begin(), v.end(), [](const vector<int>& a, const vector<int>& b) { return a[1] > b[1]; });
    vector<int> due(D + 1, 0);
    int cnt = 0, total = 0;
    for (auto& j : v) {
        int d = min(j[0], D);
        due[d]++;
        bool ok = true;
        int run = 0;
        for (int t = 1; t <= D; t++) {
            run += due[t];
            if (run > t) { ok = false; break; }
        }
        if (ok) { cnt++; total += j[1]; }
        else due[d]--;
    }
    return {cnt, total};
}
