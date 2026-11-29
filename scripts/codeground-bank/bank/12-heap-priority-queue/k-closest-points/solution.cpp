vector<vector<int>> solve(vector<vector<int>>& points, int k) {
    typedef tuple<long long, int, int> T;
    priority_queue<T> pq;  // max-heap of the k best so far
    for (auto& p : points) {
        T t((long long)p[0] * p[0] + (long long)p[1] * p[1], p[0], p[1]);
        if ((int)pq.size() < k) pq.push(t);
        else if (t < pq.top()) { pq.pop(); pq.push(t); }
    }
    vector<vector<int>> out(pq.size());
    for (int i = (int)pq.size() - 1; i >= 0; i--) {
        out[i] = {get<1>(pq.top()), get<2>(pq.top())};
        pq.pop();
    }
    return out;
}
