int solve(vector<int>& cardPoints, int k) {
    // the cards left behind form a window of n - k; minimise its sum
    int n = cardPoints.size(), w = n - k;
    long long total = 0, win = 0;
    for (int x : cardPoints) total += x;
    for (int i = 0; i < w; i++) win += cardPoints[i];
    long long low = win;
    for (int i = w; i < n; i++) {
        win += cardPoints[i] - cardPoints[i - w];
        low = min(low, win);
    }
    return (int)(total - low);
}
