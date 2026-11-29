int solve(vector<int>& fruits) {
    int n = fruits.size(), best = 0;
    for (int i = 0; i < n; i++) {
        int a = fruits[i], b = -1;
        for (int j = i; j < n; j++) {
            int x = fruits[j];
            if (x != a && x != b) {
                if (b == -1) b = x;
                else break;
            }
            best = max(best, j - i + 1);
        }
    }
    return best;
}
