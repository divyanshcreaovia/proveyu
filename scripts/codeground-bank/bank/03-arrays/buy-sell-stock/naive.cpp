int solve(vector<int>& prices) {
    int n = prices.size(), best = 0;
    for (int i = 0; i < n; i++)
        for (int j = i + 1; j < n; j++)
            best = max(best, prices[j] - prices[i]);
    return best;
}
