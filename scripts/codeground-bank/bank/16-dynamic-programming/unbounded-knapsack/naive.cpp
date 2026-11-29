int go(vector<int>& w, vector<int>& v, int cap) {
    int best = 0;
    for (size_t i = 0; i < w.size(); i++)
        if (w[i] <= cap) best = max(best, go(w, v, cap - w[i]) + v[i]);
    return best;
}
int solve(vector<int>& weights, vector<int>& values, int capacity) {
    return go(weights, values, capacity);
}
