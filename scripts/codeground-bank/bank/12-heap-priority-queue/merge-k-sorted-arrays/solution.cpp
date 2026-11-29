vector<int> solve(vector<vector<int>>& lists) {
    typedef tuple<int, int, int> T;  // value, row, index
    priority_queue<T, vector<T>, greater<T>> pq;
    for (int r = 0; r < (int)lists.size(); r++) pq.push(T(lists[r][0], r, 0));
    vector<int> out;
    while (!pq.empty()) {
        int v, r, i;
        tie(v, r, i) = pq.top(); pq.pop();
        out.push_back(v);
        if (i + 1 < (int)lists[r].size()) pq.push(T(lists[r][i + 1], r, i + 1));
    }
    return out;
}
