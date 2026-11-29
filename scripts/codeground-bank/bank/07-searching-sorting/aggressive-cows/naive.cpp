int solve(vector<int>& stalls, int k) {
    vector<int> a(stalls);
    sort(a.begin(), a.end());
    int best = 0;
    for (long long d = 1;; d++) {
        int cows = 1;
        long long last = a[0];
        for (size_t i = 1; i < a.size(); i++)
            if (a[i] - last >= d) { cows++; last = a[i]; }
        if (cows < k) return best;
        best = (int)d;
    }
}
