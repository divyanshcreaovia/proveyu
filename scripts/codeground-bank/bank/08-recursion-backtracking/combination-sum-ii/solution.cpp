// group equal values: for each distinct value choose how many copies to take
void go(const vector<pair<int,int>>& g, int i, int remain, vector<int>& cur, vector<vector<int>>& out) {
    if (remain == 0) {
        out.push_back(cur);
        return;
    }
    if (i == (int)g.size() || g[i].first > remain) return;
    int v = g[i].first, cnt = g[i].second;
    int k = 0;
    for (; k < cnt && (k + 1) * v <= remain; k++) cur.push_back(v);
    for (; k >= 0; k--) {
        go(g, i + 1, remain - k * v, cur, out);
        if (k > 0) cur.pop_back();
    }
}

vector<vector<int>> solve(vector<int>& candidates, int target) {
    map<int,int> cnt;
    for (int x : candidates) cnt[x]++;
    vector<pair<int,int>> g(cnt.begin(), cnt.end());
    vector<vector<int>> out;
    vector<int> cur;
    go(g, 0, target, cur, out);
    return out;
}
