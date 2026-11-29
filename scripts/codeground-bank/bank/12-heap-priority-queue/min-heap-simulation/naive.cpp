vector<int> solve(vector<vector<int>>& ops) {
    vector<int> a, out;
    for (auto& op : ops) {
        if (op[0] == 1) { a.push_back(op[1]); continue; }
        int m = 0;
        for (int i = 1; i < (int)a.size(); i++) if (a[i] < a[m]) m = i;
        out.push_back(a[m]);
        if (op[0] == 2) { a[m] = a.back(); a.pop_back(); }
    }
    return out;
}
