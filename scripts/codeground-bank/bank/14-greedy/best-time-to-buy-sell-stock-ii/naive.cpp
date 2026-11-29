int solve(vector<int>& prices) {
    int n = prices.size();
    vector<int> best(n, 0);  // best[i]: the most profit by the end of day i, holding nothing
    for (int i = 1; i < n; i++) {
        best[i] = best[i - 1];
        for (int j = 0; j < i; j++)  // last trade: buy on day j, sell on day i
            best[i] = max(best[i], best[j] + prices[i] - prices[j]);
    }
    return best[n - 1];
}
