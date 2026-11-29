int solve(vector<int>& weights, int days) {
    int cap = *max_element(weights.begin(), weights.end());
    for (;; cap++) {
        int d = 1, load = 0;
        for (int w : weights) {
            if (load + w > cap) { d++; load = 0; }
            load += w;
        }
        if (d <= days) return cap;
    }
}
