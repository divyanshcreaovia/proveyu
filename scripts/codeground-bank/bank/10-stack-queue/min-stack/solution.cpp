vector<int> solve(vector<vector<int>>& ops) {
    vector<int> vals, mins, res;
    for (auto& op : ops) {
        if (op[0] == 1) {
            int x = op[1];
            vals.push_back(x);
            mins.push_back(mins.empty() ? x : min(x, mins.back()));
        } else if (op[0] == 2) {
            vals.pop_back(); mins.pop_back();
        } else if (op[0] == 3) {
            res.push_back(vals.back());
        } else {
            res.push_back(mins.back());
        }
    }
    return res;
}
