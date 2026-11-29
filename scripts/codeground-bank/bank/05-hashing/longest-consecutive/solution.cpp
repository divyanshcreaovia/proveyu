int solve(vector<int>& nums) {
    vector<int> a(nums);
    sort(a.begin(), a.end());
    int best = 1, run = 1;
    for (size_t i = 1; i < a.size(); i++) {
        if (a[i] == a[i - 1]) continue;
        run = ((long long) a[i] == (long long) a[i - 1] + 1) ? run + 1 : 1;
        best = max(best, run);
    }
    return best;
}
