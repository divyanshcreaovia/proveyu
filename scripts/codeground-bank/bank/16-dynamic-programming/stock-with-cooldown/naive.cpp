int go(vector<int>& p, int i, bool holding) {
    if (i >= (int)p.size()) return 0;
    int best = go(p, i + 1, holding);  // do nothing today
    if (holding) best = max(best, p[i] + go(p, i + 2, false));
    else best = max(best, -p[i] + go(p, i + 1, true));
    return best;
}
int solve(vector<int>& prices) {
    return go(prices, 0, false);
}
