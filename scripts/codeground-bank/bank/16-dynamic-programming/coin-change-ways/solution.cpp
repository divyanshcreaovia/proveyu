int solve(vector<int>& coins, int amount) {
    int n = coins.size();
    // ways[i][s]: combinations of the first i coin types that make s. Sums the answer does not use may overflow:
    // unsigned arithmetic wraps without harm, and the answer itself fits.
    vector<vector<unsigned int>> ways(n + 1, vector<unsigned int>(amount + 1, 0));
    ways[0][0] = 1;
    for (int i = 1; i <= n; i++) {
        int c = coins[i - 1];
        for (int s = 0; s <= amount; s++) {
            ways[i][s] = ways[i - 1][s];
            if (s >= c) ways[i][s] += ways[i][s - c];
        }
    }
    return (int)ways[n][amount];
}
