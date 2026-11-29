static int findSlot(vector<int>& par, int x) {
    while (par[x] != x) { par[x] = par[par[x]]; x = par[x]; }
    return x;
}

vector<int> solve(vector<vector<int>>& jobs) {
    int n = jobs.size(), maxD = 0;
    for (auto& j : jobs) maxD = max(maxD, j[0]);
    int lim = min(maxD, n);
    vector<int> par(lim + 1);
    for (int i = 0; i <= lim; i++) par[i] = i;  // par chain leads to the latest free slot (0 = none)
    vector<pair<int, int>> v;
    for (auto& j : jobs) v.push_back(make_pair(-j[1], min(j[0], lim)));
    sort(v.begin(), v.end());
    int cnt = 0, total = 0;
    for (auto& p : v) {
        int s = findSlot(par, p.second);
        if (s == 0) continue;
        par[s] = s - 1;
        cnt++;
        total -= p.first;
    }
    return {cnt, total};
}
