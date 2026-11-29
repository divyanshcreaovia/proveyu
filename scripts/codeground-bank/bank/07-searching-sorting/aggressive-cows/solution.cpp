int solve(vector<int>& stalls, int k) {
    vector<int> a(stalls);
    sort(a.begin(), a.end());
    long long lo = 1, hi = (long long)a.back() - a[0] + 1;  // lo fits, hi does not
    while (hi - lo > 1) {
        long long d = (lo + hi) / 2;
        int cows = 1;
        long long last = a[0];
        for (size_t i = 1; i < a.size() && cows < k; i++)
            if (a[i] - last >= d) { cows++; last = a[i]; }
        if (cows >= k) lo = d; else hi = d;
    }
    return (int)lo;
}
