int solve(vector<int>& citations) {
    int n = citations.size(), best = 0;
    for (int h = 0; h <= n; h++) {
        int cnt = 0;
        for (int c : citations) if (c >= h) cnt++;
        if (cnt >= h) best = h;
    }
    return best;
}
