int go(vector<int>& h, int k, int i) {
    if (i == 0) return 0;
    int best = INT_MAX;
    for (int j = max(0, i - k); j < i; j++) best = min(best, go(h, k, j) + abs(h[i] - h[j]));
    return best;
}
int solve(vector<int>& heights, int k) {
    return go(heights, k, (int)heights.size() - 1);
}
