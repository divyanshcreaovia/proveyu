void go(const vector<int>& c, int start, int remain, vector<int>& cur, vector<vector<int>>& out) {
    if (remain == 0) {
        out.push_back(cur);
        return;
    }
    for (int i = start; i < (int)c.size() && c[i] <= remain; i++) {
        cur.push_back(c[i]);
        go(c, i, remain - c[i], cur, out);
        cur.pop_back();
    }
}

vector<vector<int>> solve(vector<int>& candidates, int target) {
    vector<int> c = candidates;
    sort(c.begin(), c.end());
    vector<vector<int>> out;
    vector<int> cur;
    go(c, 0, target, cur, out);
    return out;
}
