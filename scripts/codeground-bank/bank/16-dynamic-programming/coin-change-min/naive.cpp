int go(vector<int>& coins, int a) {
    if (a == 0) return 0;
    int best = -1;
    for (int c : coins)
        if (c <= a) {
            int r = go(coins, a - c);
            if (r >= 0 && (best < 0 || r + 1 < best)) best = r + 1;
        }
    return best;
}
int solve(vector<int>& coins, int amount) {
    return go(coins, amount);
}
