static bool fits(const vector<int>& w, int days, int cap) {
    int used = 0, cur = cap;  // cur: room left on the current day
    for (int x : w) {
        if (x > cur) { if (++used > days) return false; cur = cap; }
        cur -= x;
    }
    return used <= days;
}

int solve(vector<int>& weights, int days) {
    int lo = 0, hi = 0;
    for (int x : weights) { lo = max(lo, x); hi += x; }
    lo--;  // lo never fits, hi always fits
    // the first day starts when the first package is loaded
    while (hi - lo > 1) {
        int mid = lo + (hi - lo) / 2;
        if (fits(weights, days - 1, mid)) hi = mid; else lo = mid;
    }
    return hi;
}
