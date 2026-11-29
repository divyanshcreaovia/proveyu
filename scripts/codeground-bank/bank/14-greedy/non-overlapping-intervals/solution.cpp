int solve(vector<vector<int>>& intervals) {
    vector<pair<int, int>> v;
    for (auto& r : intervals) v.push_back(make_pair(r[1], r[0]));
    sort(v.begin(), v.end());
    int kept = 0;
    long long last = LLONG_MIN;
    for (auto& p : v)
        if (p.second >= last) { kept++; last = p.first; }
    return (int)v.size() - kept;
}
