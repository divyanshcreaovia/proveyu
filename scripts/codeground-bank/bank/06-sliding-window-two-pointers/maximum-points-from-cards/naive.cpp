int solve(vector<int>& cardPoints, int k) {
    int n = cardPoints.size();
    long long best = 0;
    for (int i = 0; i <= k; i++) {
        long long s = 0;
        for (int j = 0; j < i; j++) s += cardPoints[j];
        for (int j = n - (k - i); j < n; j++) s += cardPoints[j];
        best = max(best, s);
    }
    return (int)best;
}
