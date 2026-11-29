int solve(vector<int>& prices) {
    int cash = 0, hold = INT_MIN / 2;  // best profit without / with a share in hand
    for (int p : prices) {
        int c = max(cash, hold + p);
        hold = max(hold, cash - p);
        cash = c;
    }
    return cash;
}
