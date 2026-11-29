int solve(vector<vector<int>>& matrix, int k) {
    typedef tuple<int, int, int> T;  // value, row, column
    priority_queue<T, vector<T>, greater<T>> pq;
    int rows = matrix.size(), cols = matrix[0].size();
    for (int i = 0; i < rows; i++) pq.push(T(matrix[i][0], i, 0));
    int v = 0, r, c;
    for (int t = 0; t < k; t++) {
        tie(v, r, c) = pq.top(); pq.pop();
        if (c + 1 < cols) pq.push(T(matrix[r][c + 1], r, c + 1));
    }
    return v;
}
