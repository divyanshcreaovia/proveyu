vector<int> solve(vector<vector<int>>& ops) {
    vector<int> q, res;
    size_t head = 0;
    for (auto& op : ops) {
        if (op[0] == 1) q.push_back(op[1]);
        else if (op[0] == 2) res.push_back(q[head++]);
        else if (op[0] == 3) res.push_back(q[head]);
        else res.push_back(head == q.size() ? 1 : 0);
    }
    return res;
}
