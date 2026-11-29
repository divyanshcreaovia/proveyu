vector<int> solve(vector<int>& nums, int k) {
    priority_queue<int, vector<int>, greater<int>> pq;
    vector<int> out;
    for (int x : nums) {
        pq.push(x);
        if ((int)pq.size() > k) { out.push_back(pq.top()); pq.pop(); }
    }
    while (!pq.empty()) { out.push_back(pq.top()); pq.pop(); }
    return out;
}
