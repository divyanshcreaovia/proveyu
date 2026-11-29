vector<int> solve(vector<int>& ops) {
    vector<int> q, res;
    size_t head = 0;
    for (int x : ops) {
        if (x > 0) q.push_back(x);
        else if (head == q.size()) res.push_back(-1);
        else res.push_back(q[head++]);
    }
    return res;
}
