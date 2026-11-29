int go(vector<int>& d, int i, int j) {
    if (j - i < 2) return 0;
    int best = INT_MAX;
    for (int k = i + 1; k < j; k++) best = min(best, go(d, i, k) + go(d, k, j) + d[i] * d[k] * d[j]);
    return best;
}
int solve(vector<int>& dims) {
    return go(dims, 0, dims.size() - 1);
}
