int go(vector<int>& h, int i) {
    if (i == 0) return 0;
    int best = go(h, i - 1) + abs(h[i] - h[i - 1]);
    if (i >= 2) best = min(best, go(h, i - 2) + abs(h[i] - h[i - 2]));
    return best;
}
int solve(vector<int>& heights) {
    return go(heights, (int)heights.size() - 1);
}
