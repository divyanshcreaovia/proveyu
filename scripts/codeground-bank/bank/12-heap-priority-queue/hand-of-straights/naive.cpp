bool solve(vector<int>& hand, int groupSize) {
    int n = hand.size();
    if (n % groupSize) return false;
    vector<bool> used(n, false);
    for (int done = 0; done < n; done += groupSize) {
        int m = -1;
        for (int i = 0; i < n; i++) if (!used[i] && (m < 0 || hand[i] < hand[m])) m = i;
        used[m] = true;
        for (int w = hand[m] + 1; w < hand[m] + groupSize; w++) {
            int f = -1;
            for (int i = 0; i < n && f < 0; i++) if (!used[i] && hand[i] == w) f = i;
            if (f < 0) return false;
            used[f] = true;
        }
    }
    return true;
}
