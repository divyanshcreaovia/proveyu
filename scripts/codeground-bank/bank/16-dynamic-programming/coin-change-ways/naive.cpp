int go(vector<int>& c, int i, int left) {
    if (left == 0) return 1;
    if (i == (int)c.size() || left < 0) return 0;
    return go(c, i, left - c[i]) + go(c, i + 1, left);
}
int solve(vector<int>& coins, int amount) {
    return go(coins, 0, amount);
}
