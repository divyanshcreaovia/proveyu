int solve(vector<int>& weights, vector<int>& values, int capacity) {
    int n = weights.size();
    vector<vector<int>> best(n + 1, vector<int>(capacity + 1, 0));  // best[i][c]: first i items, weight <= c
    for (int i = 1; i <= n; i++)
        for (int c = 0; c <= capacity; c++) {
            best[i][c] = best[i - 1][c];
            if (weights[i - 1] <= c) best[i][c] = max(best[i][c], best[i - 1][c - weights[i - 1]] + values[i - 1]);
        }
    return best[n][capacity];
}
