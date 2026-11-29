int solve(vector<int>& fruits) {
    // a, b: the two types of the current run; lastRun: length of the trailing block of the last type seen
    int a = -1, b = -1, cur = 0, lastRun = 0, best = 0;
    for (int x : fruits) {
        if (x == a || x == b) cur++;
        else cur = lastRun + 1;
        if (x == b) lastRun++;
        else { lastRun = 1; a = b; b = x; }
        best = max(best, cur);
    }
    return best;
}
