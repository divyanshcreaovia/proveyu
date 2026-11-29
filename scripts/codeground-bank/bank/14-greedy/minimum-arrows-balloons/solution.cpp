int solve(vector<vector<int>>& points) {
    // sort by left end and keep the smallest right end of the current group
    vector<pair<int, int>> v;
    for (auto& p : points) v.push_back(make_pair(p[0], p[1]));
    sort(v.begin(), v.end());
    int arrows = 1, end = v[0].second;
    for (size_t i = 1; i < v.size(); i++) {
        if (v[i].first > end) { arrows++; end = v[i].second; }
        else end = min(end, v[i].second);
    }
    return arrows;
}
