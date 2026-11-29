int solve(vector<int>& nums, int k) {
    vector<int> a = nums;
    int best = 0;
    for (int t = 0; t < k; t++) {
        int m = 0;
        for (int i = 1; i < (int)a.size(); i++) if (a[i] > a[m]) m = i;
        best = a[m];
        a[m] = a.back(); a.pop_back();
    }
    return best;
}
