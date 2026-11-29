// with m drops and k eggs, sum_{i=1..k} C(m, i) floors can be settled (capped at n to avoid overflow)
long long reach(int m, int k, int n) {
    long long total = 0, c = 1;
    for (int i = 1; i <= k && i <= m; i++) {
        c = c * (m - i + 1) / i;
        total += c;
        if (total >= n) return n;
    }
    return total;
}
int solve(int eggs, int floors) {
    int lo = 1, hi = floors;  // floors drops always suffice (one by one from the bottom)
    while (lo < hi) {
        int mid = (lo + hi) / 2;
        if (reach(mid, eggs, floors) >= floors) hi = mid; else lo = mid + 1;
    }
    return lo;
}
