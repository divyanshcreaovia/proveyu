int solve(vector<int>& a, vector<int>& b, int k) {
    // smallest value v with at least k values <= v
    long long lo = -1000000000LL, hi = 1000000000LL;
    while (lo < hi) {
        long long mid = lo + (hi - lo) / 2;  // floor for negatives too, since hi - lo >= 0
        long long c = (upper_bound(a.begin(), a.end(), mid) - a.begin()) + (upper_bound(b.begin(), b.end(), mid) - b.begin());
        if (c >= k) hi = mid; else lo = mid + 1;
    }
    return (int)lo;
}
