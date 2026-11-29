vector<vector<int>> solve(vector<vector<int>>& intervals, vector<int>& newInterval) {
    vector<vector<int>> res;
    int s = newInterval[0], e = newInterval[1];
    bool placed = false;
    for (auto& r : intervals) {
        if (r[1] < s) res.push_back(r);
        else if (r[0] > e) {
            if (!placed) { res.push_back({s, e}); placed = true; }
            res.push_back(r);
        } else {
            s = min(s, r[0]);
            e = max(e, r[1]);
        }
    }
    if (!placed) res.push_back({s, e});
    return res;
}
