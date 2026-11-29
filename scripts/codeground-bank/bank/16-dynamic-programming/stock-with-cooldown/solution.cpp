// cash[i]: best profit after day i with no share; hold[i]: best profit after day i holding one.
// Buying on day i needs the cash of day i - 2 (day i - 1 may be the cooldown after a sale).
int solve(vector<int>& prices) {
    int n = prices.size();
    vector<int> cash(n, 0), hold(n, 0);
    hold[0] = -prices[0];
    for (int i = 1; i < n; i++) {
        cash[i] = max(cash[i - 1], hold[i - 1] + prices[i]);
        int before = i >= 2 ? cash[i - 2] : 0;
        hold[i] = max(hold[i - 1], before - prices[i]);
    }
    return cash[n - 1];
}
