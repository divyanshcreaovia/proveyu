int go(vector<int>& w, vector<int>& v, int i, int cap) {
    if (i == (int)w.size()) return 0;
    int best = go(w, v, i + 1, cap);
    if (w[i] <= cap) best = max(best, v[i] + go(w, v, i + 1, cap - w[i]));
    return best;
}
int solve(vector<int>& weights, vector<int>& values, int capacity) {
    return go(weights, values, 0, capacity);
}
