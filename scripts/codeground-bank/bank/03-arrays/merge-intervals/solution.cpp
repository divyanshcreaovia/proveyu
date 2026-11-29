vector<vector<int>> solve(vector<vector<int>>& intervals) {
    vector<pair<int, int>> ev;  // sweep: +1 at start, -1 after end; starts before ends at equal points
    for (auto& v : intervals) { ev.push_back({v[0], -1}); ev.push_back({v[1], 1}); }
    sort(ev.begin(), ev.end());
    vector<vector<int>> out;
    int depth = 0, start = 0;
    for (auto& e : ev) {
        if (e.second == -1) { if (depth++ == 0) start = e.first; }
        else if (--depth == 0) out.push_back({start, e.first});
    }
    return out;
}
