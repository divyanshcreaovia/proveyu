int solve(vector<int>& arrival, vector<int>& departure) {
    int n = arrival.size(), best = 0;
    for (int i = 0; i < n; i++) {
        int cnt = 0;
        for (int j = 0; j < n; j++)
            if (arrival[j] <= arrival[i] && arrival[i] <= departure[j]) cnt++;
        best = max(best, cnt);
    }
    return best;
}
