int solve(vector<int>& arrival, vector<int>& departure) {
    vector<int> diff(2362, 0);
    for (size_t i = 0; i < arrival.size(); i++) {
        diff[arrival[i]]++;
        diff[departure[i] + 1]--;
    }
    int cur = 0, best = 0;
    for (int t = 0; t < 2362; t++) {
        cur += diff[t];
        best = max(best, cur);
    }
    return best;
}
