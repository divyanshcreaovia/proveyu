int solve(vector<int>& piles, int h) {
    long long total = 0;
    int top = 0;
    for (int p : piles) { total += p; top = max(top, p); }
    long long lo = max(1LL, (total + h - 1) / h), hi = top;   // the answer lies in [ceil(total / h), max pile]
    while (lo < hi) {
        long long k = (lo + hi) / 2;
        long long hours = 0;
        for (int p : piles) {
            hours += (p + k - 1) / k;
            if (hours > h) break;
        }
        if (hours <= h) hi = k; else lo = k + 1;
    }
    return (int)lo;
}
