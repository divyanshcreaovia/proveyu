int go(vector<int>& cost, int i) {
    if (i >= (int)cost.size()) return 0;
    return cost[i] + min(go(cost, i + 1), go(cost, i + 2));
}
int solve(vector<int>& cost) {
    return min(go(cost, 0), go(cost, 1));
}
