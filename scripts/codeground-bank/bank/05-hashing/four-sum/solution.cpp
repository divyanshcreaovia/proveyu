vector<vector<int>> solve(vector<int>& nums, int target) {
    // a <= b <= c over the distinct values, d = target - a - b - c looked up in a count map (d >= c), multiplicities checked
    map<long long, int> cnt;
    for (int v : nums) cnt[v]++;
    vector<long long> u;
    for (auto& e : cnt) u.push_back(e.first);
    unordered_map<long long, int> have(cnt.begin(), cnt.end());
    vector<vector<int>> out;
    int m = u.size();
    for (int x = 0; x < m; x++)
        for (int y = x; y < m; y++)
            for (int z = y; z < m; z++) {
                long long d = (long long) target - u[x] - u[y] - u[z];
                if (d < u[z]) break;
                auto it = have.find(d);
                if (it == have.end()) continue;
                map<long long, int> need;
                need[u[x]]++; need[u[y]]++; need[u[z]]++; need[d]++;
                bool ok = true;
                for (auto& e : need) if (have[e.first] < e.second) ok = false;
                if (ok) out.push_back({(int) u[x], (int) u[y], (int) u[z], (int) d});
            }
    return out;
}
