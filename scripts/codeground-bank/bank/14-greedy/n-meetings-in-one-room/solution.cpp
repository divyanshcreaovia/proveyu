int solve(vector<int>& start, vector<int>& end) {
    int n = start.size();
    vector<pair<int, int>> m(n);
    for (int i = 0; i < n; i++) m[i] = make_pair(end[i], start[i]);
    sort(m.begin(), m.end());
    long long last = -1;
    int count = 0;
    for (auto& p : m)
        if (p.second > last) { count++; last = p.first; }
    return count;
}
