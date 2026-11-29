int solve(vector<vector<int>>& heights) {
    int r = heights.size(), c = heights[0].size();
    vector<int> best(r * c, INT_MAX);
    priority_queue<pair<int, int>, vector<pair<int, int>>, greater<pair<int, int>>> pq;
    best[0] = 0;
    pq.push({0, 0});
    int dr[] = {-1, 1, 0, 0}, dc[] = {0, 0, -1, 1};
    while (!pq.empty()) {
        int e = pq.top().first, u = pq.top().second;
        pq.pop();
        if (e > best[u]) continue;
        if (u == r * c - 1) return e;
        int i = u / c, j = u % c;
        for (int k = 0; k < 4; k++) {
            int a = i + dr[k], b = j + dc[k];
            if (a < 0 || a >= r || b < 0 || b >= c) continue;
            int ne = max(e, abs(heights[a][b] - heights[i][j]));
            if (ne < best[a * c + b]) { best[a * c + b] = ne; pq.push({ne, a * c + b}); }
        }
    }
    return best[r * c - 1];
}
